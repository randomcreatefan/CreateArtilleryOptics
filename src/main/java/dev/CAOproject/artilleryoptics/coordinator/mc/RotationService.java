// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityStore;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.integration.cbc.MountAimer;
import dev.CAOproject.artilleryoptics.rotation.AimController;
import dev.CAOproject.artilleryoptics.rotation.AxisCalibration;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.solution.FiringSolution;
import dev.CAOproject.artilleryoptics.solution.FiringSolver;
import dev.CAOproject.artilleryoptics.solution.SolutionFormat;
import dev.CAOproject.artilleryoptics.solution.SolveResult;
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
 * The Coordinator turning a registered cannon to a firing position (M10/M12 groundwork). An order holds a target point and the
 * LOW or HIGH branch; every tick the mount's own stored yaw and pitch are nudged toward the solved bearing and elevation, at the
 * configured speed, inside the cannon's own elevation limits (rotation.json). The solution is re-solved every 5 ticks because the
 * muzzle moves as the barrel turns. It solves against the reference load, not the loaded round. The direction of CBC's angles is
 * learned per mount (AxisCalibration). It never fires and never touches the loaded contents. NOT compiled or tested through Loom yet;
 * the aiming maths (AimController, AxisCalibration) is unit-tested.
 */
public final class RotationService {
    private static final int RESOLVE_INTERVAL_TICKS = 5;
    private static final int MAX_PENDING_TICKS = 40;
    private static final int MAX_WAIT_FOR_POWER_TICKS = 1200;
    /** Within this many degrees on both axes the order is settling: the target is no longer re-solved. */
    private static final double SETTLE_BAND_DEGREES = 0.5;
    /** Ticks spent settling (inside the band, tight tolerance not reached) before the order ends with its residual error. */
    private static final int SETTLE_TICKS = 20;
    /** Inside this many degrees only a fraction of the error is commanded per tick, so lag in the measured pose cannot overshoot. */
    private static final double SLOW_ZONE_DEGREES = 2.0;
    private static final double SLOW_ZONE_GAIN = 0.5;

    private static final class Order {
        UUID player;
        String coordinatorId;
        Identifier dimension;
        BlockPos pos;
        double tx, ty, tz;
        boolean high, fireOnArrival, holds;
        double bearing, elevation, minElevation, maxElevation;
        final AxisCalibration yaw = new AxisCalibration();
        final AxisCalibration pitch = new AxisCalibration();
        int ticks, pendingTicks, waitedForPower, settleTicks;
        double bearingError = Double.NaN, elevationError = Double.NaN;
        int state = dev.CAOproject.artilleryoptics.map.RotationReadout.TURNING;
        String cannon;
        CannonIdentity identity;
    }

    private static final Map<String, Order> ORDERS = new HashMap<>();

    private RotationService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RotationService::tick);
        // Orders are static: without this they would carry over into the next world opened in the same game session.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ORDERS.clear());
    }

    public static int activeOrders() { return ORDERS.size(); }

    public static boolean hasOrder(CannonIdentity cannon) {
        return ORDERS.values().stream().anyMatch(o -> o.cannon.equals(cannon.format()));
    }

    /** What the map shows for one cannon's order: null when it has none. Read only; the numbers are those of the last tick. */
    public static OrderStatus statusOf(CannonIdentity cannon) {
        for (Order o : ORDERS.values()) {
            if (o.identity == null || !o.identity.equals(cannon)) continue;
            return new OrderStatus(cannon.x(), cannon.y(), cannon.z(), cannon.generation(), o.tx, o.ty, o.tz, o.high, o.fireOnArrival,
                (float) o.bearingError, (float) o.elevationError, o.state);
        }
        return null;
    }

    public static List<String> describe() {
        return ORDERS.values().stream().map(o -> String.format("%s: %s target %.1f, %.1f, %.1f (%s), aiming at bearing %.1f elevation %.2f, %d ticks",
            o.cannon, o.coordinatorId, o.tx, o.ty, o.tz, o.high ? "HIGH" : "LOW", o.bearing, o.elevation, o.ticks)).toList();
    }

    /** The active orders of one Coordinator as punch card entries (for recording a card). */
    public static List<dev.CAOproject.artilleryoptics.punchcard.PunchCard.Entry> ordersOf(String coordinatorId) {
        List<dev.CAOproject.artilleryoptics.punchcard.PunchCard.Entry> out = new java.util.ArrayList<>();
        for (Order o : ORDERS.values()) {
            if (o.identity == null || !o.coordinatorId.equals(coordinatorId)) continue;
            out.add(new dev.CAOproject.artilleryoptics.punchcard.PunchCard.Entry(o.identity, o.tx, o.ty, o.tz,
                o.high ? dev.CAOproject.artilleryoptics.punchcard.PunchCard.Branch.HIGH : dev.CAOproject.artilleryoptics.punchcard.PunchCard.Branch.LOW));
        }
        return out;
    }

    /** A volley's order is kept, not cancelled, while its cannon cannot be reached. */
    static void holdWhileUnavailable(CannonIdentity cannon) {
        ORDERS.values().stream().filter(o -> o.cannon.equals(cannon.format())).forEach(o -> o.holds = true);
    }

    /** Stops the order on a cannon; returns whether there was one. */
    public static boolean cancel(CannonIdentity cannon) {
        return ORDERS.values().removeIf(o -> o.cannon.equals(cannon.format()));
    }

    /** Starts (or replaces) an order. Returns the message for the player. */
    public static String order(ServerPlayerEntity player, Coordinator coordinator, CannonIdentity cannon, double x, double y, double z, boolean high) {
        return order(player, coordinator, cannon, x, y, z, high, false);
    }

    /** As above; with fireOnArrival the cannon fires once it is in position (explicit confirmation is the caller's job). */
    public static String order(ServerPlayerEntity player, Coordinator coordinator, CannonIdentity cannon, double x, double y, double z, boolean high, boolean fireOnArrival) {
        RotationConfig.Values cfg = RotationConfig.get();
        if (!cfg.enabled()) return "Rotation is off (mode OFF in config/artillery_optics/rotation.json).";
        MinecraftServer server = player.getServer();
        if (!CannonIdentityStore.get(server).registry().isValid(cannon)) return "That cannon's identity is no longer valid.";
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return "The cannon is not loaded.";
        }
        if (!MountAimer.available()) return "This CBC build's mount angles were not found by the mod (see the [rotation] line in the log); it will not guess.";
        Order o = new Order();
        o.player = player.getUuid();
        o.coordinatorId = coordinator.id();
        o.dimension = dimension;
        o.pos = pos;
        o.tx = x;
        o.ty = y;
        o.tz = z;
        o.high = high;
        o.fireOnArrival = fireOnArrival;
        o.cannon = cannon.format();
        o.identity = cannon;
        String why = solve(world, mount, o);
        if (why != null) return why;
        ORDERS.put(CbcBridge.mountKey(world, pos), o);
        ArtilleryOptics.LOGGER.info("[rotation] {} ordered by {} to ({}, {}, {}) {}: bearing {} elevation {}", o.cannon, player.getName().getString(),
            x, y, z, high ? "HIGH" : "LOW", String.format("%.2f", o.bearing), String.format("%.2f", o.elevation));
        return String.format("%s turning to bearing %.1f, elevation %.2f (%s) at %.0f/%.0f deg per second.", o.cannon, o.bearing, o.elevation,
            high ? "HIGH" : "LOW", cfg.yawDegreesPerSecond(), cfg.pitchDegreesPerSecond());
    }

    /** Solves the order against the reference load; null on success, otherwise why not. */
    private static String solve(ServerWorld world, CannonMountBlockEntity mount, Order o) {
        CbcBridge.Outcome outcome = CbcBridge.solving(world, mount);
        if (!outcome.isOk()) return outcome.error();
        CbcBridge.Snapshot s = outcome.snapshot();
        SolveResult r = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(), s.minElevationDegrees(),
            s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), new Vec3d(o.tx, o.ty, o.tz));
        if (!r.solved()) return "No solution: " + String.join("; ", SolutionFormat.compact(r));
        for (FiringSolution sol : r.solutions()) {
            if ((sol.branch() == FiringSolution.Branch.HIGH) == o.high) {
                o.bearing = r.bearingDegrees();
                o.elevation = sol.elevationDegrees();
                o.minElevation = s.minElevationDegrees();
                o.maxElevation = s.maxElevationDegrees();
                return null;
            }
        }
        return "No " + (o.high ? "HIGH" : "LOW") + " solution for that target (the other branch exists or the limit prevents it).";
    }

    private static void notify(MinecraftServer server, Order o, String message) {
        ServerPlayerEntity p = server.getPlayerManager().getPlayer(o.player);
        if (p != null) p.sendMessage(Text.literal(message), true);
        ArtilleryOptics.LOGGER.info("[rotation] {}: {}", o.cannon, message);
    }

    private static void tick(MinecraftServer server) {
        if (ORDERS.isEmpty()) return;
        RotationConfig.Values cfg = RotationConfig.get();
        double yawStep = cfg.yawDegreesPerSecond() / 20.0;
        double pitchStep = cfg.pitchDegreesPerSecond() / 20.0;
        for (Iterator<Order> it = ORDERS.values().iterator(); it.hasNext();) {
            Order o = it.next();
            if (!cfg.enabled()) { it.remove(); continue; }
            if (o.holds && VolleyService.mustWait(server, o.identity)) {
                o.state = dev.CAOproject.artilleryoptics.map.RotationReadout.HELD;
                continue;
            }
            ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, o.dimension));
            if (world == null || !world.isChunkLoaded(o.pos.getX() >> 4, o.pos.getZ() >> 4)
                || !(world.getBlockEntity(o.pos) instanceof CannonMountBlockEntity mount) || !CbcBridge.isAssembledBigCannon(mount)) {
                notify(server, o, "order cancelled: the cannon is not loaded or no longer assembled.");
                it.remove();
                continue;
            }
            if (cfg.requireKineticPower()
                    && Math.abs(mount.getPitchSpeed()) < 1.0e-3F
                    && Math.abs(mount.getYawSpeed()) < 1.0e-3F) {
                o.state = dev.CAOproject.artilleryoptics.map.RotationReadout.WAITING_POWER;
                if (++o.waitedForPower > MAX_WAIT_FOR_POWER_TICKS) {
                    notify(server, o, "order cancelled: the mount has had no kinetic power for 60 s.");
                    it.remove();
                }
                continue;
            }
            Vec3d bore = CbcBridge.bore(mount);
            float[] angles = MountAimer.read(mount);
            if (bore == null || angles == null) {
                notify(server, o, "order cancelled: could not read the mount's angles.");
                it.remove();
                continue;
            }
            o.ticks++;
            if (o.ticks % RESOLVE_INTERVAL_TICKS == 1 && o.settleTicks == 0) {
                String why = solve(world, mount, o);
                if (why != null) {
                    notify(server, o, "order cancelled: " + why);
                    it.remove();
                    continue;
                }
            }
            double bearing = ((Math.toDegrees(Math.atan2(bore.x(), -bore.z())) % 360.0) + 360.0) % 360.0;
            double elevation = Math.toDegrees(Math.atan2(bore.y(), Math.hypot(bore.x(), bore.z())));
            o.yaw.observe(bearing, true);
            o.pitch.observe(elevation, false);
            o.pendingTicks = (o.yaw.waiting() || o.pitch.waiting()) ? o.pendingTicks + 1 : 0;
            if (o.pendingTicks > MAX_PENDING_TICKS) {
                notify(server, o, "order cancelled: the mount did not respond to angle changes (CBC angles may not drive the contraption; see docs/R27).");
                it.remove();
                continue;
            }
            o.state = dev.CAOproject.artilleryoptics.map.RotationReadout.TURNING;
            o.bearingError = AimController.angleDiff(o.bearing, bearing);
            o.elevationError = o.elevation - elevation;
            AimController.Step step = AimController.step(new AimController.Pose(bearing, elevation), new AimController.Pose(o.bearing, o.elevation),
                yawStep, pitchStep, o.minElevation, o.maxElevation);
            o.settleTicks = Math.max(Math.abs(o.bearingError), Math.abs(step.targetElevation() - elevation)) <= SETTLE_BAND_DEGREES
                ? o.settleTicks + 1 : 0;
            if (o.ticks % 20 == 0) {
                ArtilleryOptics.LOGGER.debug("[rotation] {} err bearing {} elevation {} settle {}", o.cannon,
                    String.format("%.3f", o.bearingError), String.format("%.3f", step.targetElevation() - elevation), o.settleTicks);
            }
            boolean settled = o.settleTicks >= SETTLE_TICKS;
            if (step.arrived() || settled) {
                if (settled && !step.arrived()) {
                    ArtilleryOptics.LOGGER.info("[rotation] {} settled with residual error bearing {} elevation {} (tight tolerance never reached)",
                        o.cannon, String.format("%.3f", o.bearingError), String.format("%.3f", step.targetElevation() - elevation));
                }
                String fired = o.fireOnArrival ? RemoteFire.press(world, mount) : null;
                notify(server, o, String.format("in position: bearing %.2f, elevation %.2f.", bearing, elevation)
                    + (o.fireOnArrival ? (fired == null ? " Fired." : " Not fired: " + fired) : ""));
                it.remove();
                continue;
            }
            double dBearing = Math.abs(step.dBearing()) < SLOW_ZONE_DEGREES ? step.dBearing() * SLOW_ZONE_GAIN : step.dBearing();
            double dElevation = Math.abs(step.dElevation()) < SLOW_ZONE_DEGREES ? step.dElevation() * SLOW_ZONE_GAIN : step.dElevation();
            float newYaw = angles[0];
            float newPitch = angles[1];
            if (!o.yaw.waiting() && Math.abs(dBearing) > 1.0e-9) {
                double d = o.yaw.calibrated() ? dBearing : Math.max(-AimController.CALIBRATION_STEP_DEGREES, Math.min(AimController.CALIBRATION_STEP_DEGREES, dBearing));
                o.yaw.commanded(bearing, d * o.yaw.sign());
                newYaw += (float) (d * o.yaw.sign());
            }
            if (!o.pitch.waiting() && Math.abs(dElevation) > 1.0e-9) {
                double d = o.pitch.calibrated() ? dElevation : Math.max(-AimController.CALIBRATION_STEP_DEGREES, Math.min(AimController.CALIBRATION_STEP_DEGREES, dElevation));
                o.pitch.commanded(elevation, d * o.pitch.sign());
                newPitch += (float) (d * o.pitch.sign());
            }
            if (!MountAimer.write(mount, newYaw, newPitch)) {
                notify(server, o, "order cancelled: could not write the mount's angles.");
                it.remove();
            }
        }
    }
}
