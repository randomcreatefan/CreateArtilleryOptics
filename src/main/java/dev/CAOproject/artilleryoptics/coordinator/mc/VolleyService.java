// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityStore;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.rotation.AimController;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Coordinated volleys (M12): turn every selected cannon, check that each arrived, then fire on VolleyPlanner's schedule.
 * By default (SKIP_FAILED) a cannon that fails a check is left out and the rest carry on; with ABORT_ALL (volley.json) any failure
 * stops everything not yet fired. A confirmed volley does not depend on who ordered it: logging off, losing access or the Coordinator
 * vanishing do not stop it. The clock pauses only while nobody is
 * online. An unloaded cannon never holds up the others: they keep their timing and it fires late, once it is back and on target. One volley per Coordinator, never saved: a server shutdown drops it. NOT compiled or tested through Loom yet.
 */
public final class VolleyService {
    private static final double ON_TARGET_DEGREES = 0.5;
    private static final int MAX_AIM_TICKS = 6000;

    private record Member(CannonIdentity cannon, TargetService.Plan target, int fireTick) {}

    private static final class Volley {
        UUID player;
        String coordinatorId;
        final List<Member> members = new ArrayList<>();
        VolleyPlanner.AbortPolicy policy;
        int fired;
        boolean firing;
        int ticks;
    }

    private static final Map<String, Volley> VOLLEYS = new HashMap<>();

    private VolleyService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(VolleyService::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> VOLLEYS.clear());
    }

    public static String start(ServerPlayerEntity player, Coordinator coordinator, List<CannonIdentity> cannons, String coords,
                               PunchCard.Timing timing) {
        if (VOLLEYS.containsKey(coordinator.id())) return "A volley is already running; stop it first.";
        MinecraftServer server = player.getServer();
        Volley v = new Volley();
        v.player = player.getUuid();
        v.coordinatorId = coordinator.id();
        v.policy = VolleyConfig.abortPolicy();
        boolean skip = v.policy == VolleyPlanner.AbortPolicy.SKIP_FAILED;
        List<VolleyPlanner.Shot> shots = new ArrayList<>();
        List<TargetService.Plan> targets = new ArrayList<>();
        StringBuilder problems = new StringBuilder();
        for (CannonIdentity cannon : cannons) {
            boolean busy = RotationService.hasOrder(cannon);
            TargetService.Plan target = TargetService.plan(server, coordinator, cannon, coords);
            CannonMountBlockEntity mount = mountOf(server, cannon);
            boolean ready = !busy && mount != null && ready(server, cannon, mount);
            targets.add(target);
            shots.add(new VolleyPlanner.Shot(cannon.format(), ready ? VolleyPlanner.Readiness.READY : VolleyPlanner.Readiness.NOT_READY,
                target.ok() ? target.flightTicks() : Double.NaN));
            if (busy) problems.append(" ").append(cannon.format()).append(": already has a rotation order.");
            else if (!target.ok()) problems.append(" ").append(cannon.format()).append(": ").append(target.message()).append(".");
            else if (!ready) problems.append(" ").append(cannon.format()).append(": not loaded, assembled and ready.");
        }
        VolleyPlanner.Plan plan = VolleyPlanner.plan(shots, timing, v.policy);
        if (!plan.ok()) return plan.message() + "." + problems;
        for (int i = 0; i < cannons.size(); i++) {
            if (!plan.slots().get(i).scheduled()) continue; // slots are in the order the cannons were given
            CannonIdentity cannon = cannons.get(i);
            TargetService.Plan t = targets.get(i);
            String reply = RotationService.order(player, coordinator, cannon, t.x(), t.y(), t.z(), t.high());
            if (RotationService.hasOrder(cannon)) {
                RotationService.holdWhileUnavailable(cannon);
                v.members.add(new Member(cannon, t, plan.slots().get(i).fireTick()));
            } else if (skip) {
                problems.append(" ").append(cannon.format()).append(": ").append(reply);
            } else {
                v.members.forEach(m -> RotationService.cancel(m.cannon()));
                return "Volley aborted: " + reply;
            }
        }
        if (v.members.isEmpty()) return "No cannon can fire." + problems;
        VOLLEYS.put(coordinator.id(), v);
        return v.members.size() + " of " + cannons.size() + " cannons turning (" + v.policy + ")." + problems;
    }

    /** Stops the Coordinator's volley and its rotation orders; shots already fired are not affected. */
    public static boolean stop(String coordinatorId) {
        Volley v = VOLLEYS.remove(coordinatorId);
        if (v == null) return false;
        v.members.forEach(m -> RotationService.cancel(m.cannon()));
        return true;
    }

    /** Operator escape hatch: stops every volley, including one whose Coordinator is gone. Returns how many. */
    static int stopAll() {
        List<String> ids = List.copyOf(VOLLEYS.keySet());
        ids.forEach(VolleyService::stop);
        return ids.size();
    }

    private static CannonMountBlockEntity mountOf(MinecraftServer server, CannonIdentity c) {
        Identifier dimension = Identifier.tryParse(c.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        if (world == null || !world.isChunkLoaded(c.x() >> 4, c.z() >> 4)) return null;
        return world.getBlockEntity(new BlockPos(c.x(), c.y(), c.z())) instanceof CannonMountBlockEntity mount ? mount : null;
    }

    /** Valid identity, assembled, running and actually loaded (the real snapshot, not the reference load). */
    private static boolean ready(MinecraftServer server, CannonIdentity c, CannonMountBlockEntity mount) {
        return CannonIdentityStore.get(server).registry().isValid(c) && CbcBridge.isAssembledBigCannon(mount) && mount.isRunning()
            && CbcBridge.snapshot((ServerWorld) mount.getWorld(), mount).isOk();
    }

    private static boolean onTarget(CannonMountBlockEntity mount, TargetService.Plan t) {
        Vec3d bore = CbcBridge.bore(mount);
        if (bore == null) return false;
        double bearing = Math.toDegrees(Math.atan2(bore.x(), -bore.z()));
        double elevation = Math.toDegrees(Math.atan2(bore.y(), Math.hypot(bore.x(), bore.z())));
        return Math.abs(AimController.angleDiff(t.bearing(), bearing)) <= ON_TARGET_DEGREES
            && Math.abs(t.elevation() - elevation) <= ON_TARGET_DEGREES;
    }

    /** Null when this member may still fire, otherwise why not. */
    private static String check(MinecraftServer server, Member m) {
        CannonMountBlockEntity mount = mountOf(server, m.cannon());
        if (mount == null || !ready(server, m.cannon(), mount)) return m.cannon().format() + " is no longer ready";
        return onTarget(mount, m.target()) ? null : m.cannon().format() + " is not on target";
    }

    /** Nobody online, the chunk not loaded, or the cannon's contraption not read back yet: wait, do not treat as failed. */
    static boolean mustWait(MinecraftServer server, CannonIdentity c) {
        if (server.getPlayerManager().getPlayerList().isEmpty()) return true;
        Identifier dimension = Identifier.tryParse(c.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        if (world == null) return false;
        if (!world.isChunkLoaded(c.x() >> 4, c.z() >> 4)) return true;
        CannonMountBlockEntity mount = mountOf(server, c);
        if (mount == null) return false; // loaded and the mount is gone: a real failure
        CbcBridge.Assembly state = CbcBridge.assembly(mount);
        return state == CbcBridge.Assembly.UNRESOLVED_RUNNING || state == CbcBridge.Assembly.UNRESOLVED_UNKNOWN;
    }

    private static Coordinator coordinator(MinecraftServer server, Volley v) {
        for (Coordinator c : CoordinatorStore.get(server).registry().all()) {
            if (c.id().equals(v.coordinatorId)) return c;
        }
        return null;
    }

    private static boolean registered(MinecraftServer server, Volley v, Member m) {
        Coordinator c = coordinator(server, v);
        // A vanished Coordinator does not stop the volley; removing one cannon from an existing one leaves that cannon out.
        return c == null || c.registrations().stream().anyMatch(r -> r.cannon().equals(m.cannon()));
    }

    /** Applies the policy to one failed cannon: returns the reason to abort, or null after leaving it out. */
    private static String fail(MinecraftServer server, Volley v, Iterator<Member> it, Member m, String why) {
        if (v.policy == VolleyPlanner.AbortPolicy.ABORT_ALL) return why;
        RotationService.cancel(m.cannon());
        it.remove();
        tell(server, v, "Skipped: " + why + ".");
        return null;
    }

    private static void tell(MinecraftServer server, Volley v, String message) {
        ServerPlayerEntity p = server.getPlayerManager().getPlayer(v.player);
        if (p != null) p.sendMessage(Text.literal(message), false);
    }

    private static void tick(MinecraftServer server) {
        for (Iterator<Volley> volleys = VOLLEYS.values().iterator(); volleys.hasNext();) {
            Volley v = volleys.next();
            if (server.getPlayerManager().getPlayerList().isEmpty()) continue; // affects everyone alike, so spacing is kept
            String abort = null;
            // Only reachable cannons count towards starting the clock.
            if (!v.firing && v.members.stream().anyMatch(m -> !mustWait(server, m.cannon()))) {
                boolean turning = v.members.stream().anyMatch(m -> !mustWait(server, m.cannon()) && RotationService.hasOrder(m.cannon()));
                if (!turning || ++v.ticks > MAX_AIM_TICKS) {
                    // Preflight everyone before the first shot.
                    for (Iterator<Member> it = v.members.iterator(); abort == null && it.hasNext();) {
                        Member m = it.next();
                        if (mustWait(server, m.cannon())) continue; // checked when it fires
                        String why = RotationService.hasOrder(m.cannon()) ? m.cannon().format() + " took too long to aim"
                            : !registered(server, v, m) ? m.cannon().format() + " was removed from the Coordinator" : check(server, m);
                        if (why != null) abort = fail(server, v, it, m, why);
                    }
                    v.firing = abort == null;
                    v.ticks = 0;
                }
            }
            if (abort == null && v.firing) {
                for (Iterator<Member> it = v.members.iterator(); abort == null && it.hasNext();) {
                    Member m = it.next();
                    if (m.fireTick() > v.ticks || mustWait(server, m.cannon())) continue;
                    if (RotationService.hasOrder(m.cannon())) continue; // came back late and is still turning
                    String why = !registered(server, v, m) ? m.cannon().format() + " was removed from the Coordinator" : check(server, m);
                    if (why == null) {
                        CannonMountBlockEntity mount = mountOf(server, m.cannon());
                        String refused = RemoteFire.press((ServerWorld) mount.getWorld(), mount);
                        if (refused != null) why = m.cannon().format() + ": " + refused;
                    }
                    if (why == null) {
                        v.fired++;
                        if (v.ticks > m.fireTick()) tell(server, v, m.cannon().format() + " fired " + (v.ticks - m.fireTick()) + " ticks late.");
                        it.remove();
                    } else {
                        abort = fail(server, v, it, m, why);
                    }
                }
                v.ticks++;
            }
            if (abort != null) {
                v.members.forEach(m -> RotationService.cancel(m.cannon()));
                tell(server, v, "Volley aborted: " + abort + ". Fired before that: " + v.fired + ".");
                volleys.remove();
            } else if (v.members.isEmpty()) {
                tell(server, v, "Volley finished: " + v.fired + " fired.");
                volleys.remove();
            }
        }
    }
}
