// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.bands.BandAllocation;
import dev.CAOproject.artilleryoptics.bands.BandPlanner;
import dev.CAOproject.artilleryoptics.bands.TerrainReference;
import dev.CAOproject.artilleryoptics.integration.TerrainSampler;
import dev.CAOproject.artilleryoptics.designator.mc.DesignatorStack;
import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.mc.MagazineStore;
import dev.CAOproject.artilleryoptics.designator.ProbeMagazine;
import dev.CAOproject.artilleryoptics.integration.ProbeRuntime;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.sim.Ballistics;
import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import dev.CAOproject.artilleryoptics.sim.ProbeObservation;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import dev.CAOproject.artilleryoptics.recon.TerrainMap;
import dev.CAOproject.artilleryoptics.recon.mc.ReconService;
import dev.CAOproject.artilleryoptics.solution.Clearance;
import dev.CAOproject.artilleryoptics.solution.FiringSolver;
import dev.CAOproject.artilleryoptics.solution.SolutionFormat;
import dev.CAOproject.artilleryoptics.solution.SolveResult;
import dev.CAOproject.artilleryoptics.solution.TerrainMapHeights;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Server side of the sight. Everything the HUD shows is computed here; the client only displays it and can only
 * ask for a probe salvo, which the server validates and rate-limits (cooldown lives on the mount, not the player).
 */
public final class SightService {
    /** How far a player may be from the linked mount and still use the sight (spotters can stand away from the gun). */
    private static final int UPDATE_INTERVAL_TICKS = 4;
    private static final int RESULTS_INTERVAL_WHILE_FLYING = 8;
    private static final int TERRAIN_BIN_BLOCKS = 4;
    private static final int MAX_TERRAIN_BINS = 300;
    /** Terrain is only drawn from observations within this many blocks of the firing line. */
    private static final double TERRAIN_LATERAL_BAND = 24.0;
    private static final int MAX_PATH_POINTS_SENT = 70;
    /** Earlier salvos are sent with fewer points per path: they are context, and there can be up to 90 of them. */
    private static final int MAX_OLD_PATH_POINTS = 20;

    /** Last results version each player was sent, so unchanged results are not resent. Cleared when the sight is put away. */
    private static final Map<UUID, Long> LAST_RESULTS_VERSION = new HashMap<>();

    private SightService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SightService::tick);
        ServerPlayNetworking.registerGlobalReceiver(SightNetworking.PROBE_REQUEST,
            (server, player, handler, buf, responseSender) -> server.execute(() -> requestProbe(player)));
        ServerPlayNetworking.registerGlobalReceiver(SightNetworking.TARGET_REQUEST,
            (server, player, handler, buf, responseSender) -> {
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                server.execute(() -> requestTarget(player, x, y, z));
            });
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % UPDATE_INTERVAL_TICKS != 0) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ItemStack sight = SightLink.held(player);
            if (sight == null) {
                LAST_RESULTS_VERSION.remove(player.getUuid());
                continue;
            }
            send(player, compute(player, sight));
            sendResultsIfChanged(player, sight, server.getTicks());
        }
    }

    private static void sendResultsIfChanged(ServerPlayerEntity player, ItemStack sight, int serverTick) {
        Resolved resolved = resolve(player, sight);
        if (resolved.problem() != null) {
            LAST_RESULTS_VERSION.remove(player.getUuid());
            return;
        }
        ServerWorld world = resolved.world();
        String key = CbcBridge.mountKey(world, resolved.mount().getPos());
        ProbeSalvoManager manager = ProbeRuntime.manager(world);
        long version = manager.version(key);
        Long last = LAST_RESULTS_VERSION.get(player.getUuid());
        boolean flying = manager.activeCount(key) > 0;
        if (last != null && last == version && !(flying && serverTick % RESULTS_INTERVAL_WHILE_FLYING == 0)) return;
        LAST_RESULTS_VERSION.put(player.getUuid(), version);
        PacketByteBuf buf = PacketByteBufs.create();
        buildResults(manager, key).write(buf);
        ServerPlayNetworking.send(player, SightNetworking.PROBE_RESULTS, buf);
    }

    /** Projects the salvo's trajectories and observed terrain onto its own firing line. */
    private static ProbeResults buildResults(ProbeSalvoManager manager, String key) {
        ProbeSalvoManager.SalvoInfo salvo = manager.salvo(key);
        if (salvo == null) return ProbeResults.EMPTY;
        Vec3d origin = salvo.origin();
        double hx = salvo.bore().x();
        double hz = salvo.bore().z();
        double length = Math.hypot(hx, hz);
        if (length < 1.0e-6) { hx = 0; hz = 1; length = 1; }
        hx /= length;
        hz /= length;

        List<ProbeResults.ProbePath> paths = new ArrayList<>();
        List<ProbeSalvoManager.SalvoInfo> salvos = manager.salvos(key);
        for (ProbeFlight probe : manager.probes(key)) {
            boolean latest = probe.salvoId() == salvo.salvoId();
            if (!latest && !sameFrame(salvos, probe.salvoId(), salvo)) continue; // fired along another heading: not drawn in this plane
            List<Vec3d> path = probe.path();
            int step = Math.max(1, (int) Math.ceil(path.size() / (double) (latest ? MAX_PATH_POINTS_SENT : MAX_OLD_PATH_POINTS)));
            List<Integer> indices = new ArrayList<>();
            for (int i = 0; i < path.size(); i += step) indices.add(i);
            if (indices.get(indices.size() - 1) != path.size() - 1) indices.add(path.size() - 1);
            float[] dist = new float[indices.size()];
            float[] rel = new float[indices.size()];
            for (int i = 0; i < indices.size(); i++) {
                Vec3d point = path.get(indices.get(i));
                dist[i] = (float) ((point.x() - origin.x()) * hx + (point.z() - origin.z()) * hz);
                rel[i] = (float) (point.y() - origin.y());
            }
            paths.add(new ProbeResults.ProbePath(probe.id(), probe.salvoId(), probe.status(),
                (float) probe.launchElevationDegrees(), probe.band(), dist, rel));
        }

        float[] top = new float[MAX_TERRAIN_BINS];
        java.util.Arrays.fill(top, Float.NaN);
        int usedBins = 0;
        for (ProbeObservation observation : manager.observations(key)) {
            Vec3d hit = observation.hitPosition();
            double dx = hit.x() - origin.x();
            double dz = hit.z() - origin.z();
            double along = dx * hx + dz * hz;
            double lateral = -dx * hz + dz * hx;
            if (along < 0 || Math.abs(lateral) > TERRAIN_LATERAL_BAND) continue;
            int bin = (int) (along / TERRAIN_BIN_BLOCKS);
            if (bin >= MAX_TERRAIN_BINS) continue;
            float height = (float) (hit.y() - origin.y());
            if (Float.isNaN(top[bin]) || height > top[bin]) top[bin] = height;
            usedBins = Math.max(usedBins, bin + 1);
        }
        return new ProbeResults(true, salvo.salvoId(), (float) origin.x(), (float) origin.y(), (float) origin.z(),
            (float) hx, (float) hz, paths, TERRAIN_BIN_BLOCKS,
            java.util.Arrays.copyOf(top, usedBins));
    }

    private static boolean sameFrame(List<ProbeSalvoManager.SalvoInfo> salvos, int salvoId, ProbeSalvoManager.SalvoInfo latest) {
        for (ProbeSalvoManager.SalvoInfo info : salvos) if (info.salvoId() == salvoId) return info.sameFrameAs(latest);
        return false;
    }

    private static void send(ServerPlayerEntity player, SightState state) {
        PacketByteBuf buf = PacketByteBufs.create();
        state.write(buf);
        ServerPlayNetworking.send(player, SightNetworking.STATE, buf);
    }

    // ------------------------------------------------------------------ resolution

    private record Resolved(ServerWorld world, CannonMountBlockEntity mount, SightState problem) {
        static Resolved fail(SightState problem) { return new Resolved(null, null, problem); }
    }

    private static Resolved resolve(ServerPlayerEntity player, ItemStack sight) {
        SightLink.Target target = SightLink.read(sight);
        if (target == null) {
            return Resolved.fail(SightState.problem(SightState.Code.NOT_LINKED, "Use the sight on a cannon mount."));
        }
        ServerWorld world = player.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, target.dimension()));
        if (world == null || world != player.getServerWorld()) {
            return Resolved.fail(SightState.problem(SightState.Code.OTHER_DIMENSION, "Linked cannon is in another dimension."));
        }
        if (player.squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(target.pos())) > RangesConfig.linkRange() * RangesConfig.linkRange()) {
            return Resolved.fail(SightState.problem(SightState.Code.TOO_FAR, "Linked cannon is out of range."));
        }
        if (!world.isChunkLoaded(target.pos())) {
            return Resolved.fail(SightState.problem(SightState.Code.MOUNT_UNLOADED, "Linked cannon is not loaded."));
        }
        if (!(world.getBlockEntity(target.pos()) instanceof CannonMountBlockEntity mount)) {
            return Resolved.fail(SightState.problem(SightState.Code.MOUNT_MISSING, "Linked cannon mount no longer exists."));
        }
        return new Resolved(world, mount, null);
    }

    // ------------------------------------------------------------------ state

    /** The HUD state plus this player's magazine. The magazine is settled here so it follows the held tier. */
    private static SightState compute(ServerPlayerEntity player, ItemStack sight) {
        MinecraftServer server = player.getServer();
        MagazineStore store = MagazineStore.get(server);
        long now = server.getOverworld().getTime();
        DesignatorTier tier = DesignatorStack.tier(sight);
        ProbeMagazine magazine = store.magazine(player.getUuid(), tier.capacity(), now);
        magazine.setCapacity(tier.capacity(), now);
        store.markDirty();
        return computeCannon(player, sight).withMagazine(tier.ordinal(), magazine.probes(), magazine.capacity(),
            (float) magazine.ticksUntilNextProbe());
    }

    private static SightState computeCannon(ServerPlayerEntity player, ItemStack sight) {
        Resolved resolved = resolve(player, sight);
        if (resolved.problem() != null) return resolved.problem();
        ServerWorld world = resolved.world();
        CannonMountBlockEntity mount = resolved.mount();

        Vec3d bore = CbcBridge.bore(mount);
        if (bore == null) {
            return SightState.problem(SightState.Code.NO_CANNON, "The mount has no assembled big cannon.");
        }
        float elevation = (float) Math.toDegrees(Math.atan2(bore.y(), Math.hypot(bore.x(), bore.z())));
        float yaw = (float) Math.toDegrees(Math.atan2(-bore.x(), bore.z()));
        float bearing = (yaw + 180.0F) % 360.0F;
        if (bearing < 0) bearing += 360.0F;

        String key = CbcBridge.mountKey(world, mount.getPos());
        ProbeSalvoManager manager = ProbeRuntime.manager(world);
        int cooldown = manager.cooldownRemaining(key, world.getTime());
        int active = manager.activeCount(key);

        CbcBridge.Outcome outcome = CbcBridge.reference(world, mount);
        if (!outcome.isOk()) {
            return new SightState(SightState.Code.NO_LOAD, outcome.error(), true, elevation, bearing, false, "",
                0, 0, 0, false, 0, 0, -1, new float[SightState.RANGE_COUNT], cooldown, active, 0, 0, 0, 0F, -1F);
        }

        CbcBridge.Snapshot snapshot = outcome.snapshot();
        double speed = snapshot.input().chargePowerAsLaunchSpeed();
        float[] table = new float[SightState.RANGE_COUNT];
        for (int i = 0; i < table.length; i++) {
            double degrees = SightState.RANGE_FIRST_DEGREES + (double) i * SightState.RANGE_STEP_DEGREES;
            table[i] = (float) Ballistics.levelRange(snapshot.input().ballisticProfile(), speed, degrees);
        }
        float atBore = (float) Ballistics.levelRange(snapshot.input().ballisticProfile(), speed, elevation);
        return new SightState(SightState.Code.OK, "", true, elevation, bearing, true, snapshot.projectileName(),
            snapshot.chargesUsed(), snapshot.stress(), snapshot.maxSafeCharges(), snapshot.overloaded(),
            snapshot.spread(), snapshot.maxScatterDegrees(), atBore, table, cooldown, active, 0, 0, 0, 0F,
            reach(world, key, snapshot));
    }

    private record CachedReach(double speed, double altitude, float minDegrees, float maxDegrees, float reach) {}

    private static final Map<String, CachedReach> REACH_CACHE = new HashMap<>();

    /**
     * Greatest range the band planner will cover for this cannon, charge and ground, the same envelope a salvo would use.
     * The envelope search is cached per mount and only recomputed when the charge, the ground plane or the elevation limits
     * change, so the 4-tick HUD update stays cheap. Negative when there is no usable envelope.
     */
    private static float reach(ServerWorld world, String key, CbcBridge.Snapshot snapshot) {
        Vec3d muzzle = snapshot.input().muzzlePosition();
        double speed = snapshot.input().chargePowerAsLaunchSpeed();
        double ground = TerrainSampler.referenceGroundHeight(world, muzzle);
        double altitude = TerrainReference.altitudeRelativeToMuzzle(ground, muzzle.y());
        CachedReach cached = REACH_CACHE.get(key);
        if (cached != null && Math.abs(cached.speed() - speed) < 1.0e-6 && Math.abs(cached.altitude() - altitude) < 0.05
            && cached.minDegrees() == snapshot.minElevationDegrees() && cached.maxDegrees() == snapshot.maxElevationDegrees()) {
            return cached.reach();
        }
        BandPlanner.Envelope envelope = BandPlanner.envelope(snapshot.input().ballisticProfile(), speed,
            snapshot.minElevationDegrees(), snapshot.maxElevationDegrees(), altitude);
        float reach = envelope.usable() ? (float) envelope.maxRange() : -1F;
        REACH_CACHE.put(key, new CachedReach(speed, altitude, snapshot.minElevationDegrees(), snapshot.maxElevationDegrees(), reach));
        return reach;
    }

    // ------------------------------------------------------------------ target

    /** The rangefinder point is only a request: the server checks it is a sane distance from the player and solves it itself. */
    /** Sanity bound on target coordinates (world border scale); there is no range limit on a target. */
    private static final double MAX_TARGET_COORDINATE = 3.0e7;
    private static final java.time.format.DateTimeFormatter TARGET_ID_FORMAT =
        java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(java.time.ZoneOffset.UTC);

    private static void requestTarget(ServerPlayerEntity player, double x, double y, double z) {
        ItemStack sight = SightLink.held(player);
        if (sight == null) return;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
            || Math.abs(x) > MAX_TARGET_COORDINATE || Math.abs(z) > MAX_TARGET_COORDINATE || Math.abs(y) > 4096.0) {
            return;
        }
        String id = "T" + TARGET_ID_FORMAT.format(java.time.Instant.now());
        List<String> lines;
        Resolved resolved = resolve(player, sight);
        if (resolved.problem() != null) {
            lines = List.of(resolved.problem().message());
        } else {
            CbcBridge.Outcome outcome = CbcBridge.solving(resolved.world(), resolved.mount());
            if (!outcome.isOk()) {
                lines = List.of(outcome.error());
            } else {
                CbcBridge.Snapshot s = outcome.snapshot();
                SolveResult result = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
                    s.minElevationDegrees(), s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), new Vec3d(x, y, z));
                lines = new ArrayList<>(SolutionFormat.compact(result));
                if (!result.solutions().isEmpty()) {
                    // The linked cannon's own probes are the known ground on the path: the same merged map the client draws on its
                    // radar, built from this cannon's observations (LIVE and STALE; the store keeps at most 5 minutes of them).
                    // Unknown columns never block, so with no probes on the path no line is added and the reply is as before.
                    TerrainMap probed = new TerrainMap();
                    for (SphereObservation o : ReconService.store().observations(s.input().mountKey())) probed.add(o);
                    List<Clearance.Checked> checked = Clearance.checkAll(s.input().ballisticProfile(),
                        s.input().chargePowerAsLaunchSpeed(), s.input().muzzlePosition(), result, new TerrainMapHeights(probed));
                    String verdict = Clearance.summary(checked);
                    if (verdict != null) {
                        int at = lines.get(lines.size() - 1).equals("ESTIMATED") ? lines.size() - 1 : lines.size();
                        lines.add(at, verdict); // ESTIMATED stays the last line
                    }
                }
            }
        }
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(id, 32);
        buf.writeVarInt(lines.size());
        for (String line : lines) buf.writeString(line, 256);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        ServerPlayNetworking.send(player, SightNetworking.TARGET_RESULT, buf);
    }

    // ------------------------------------------------------------------ probe request

    private static void requestProbe(ServerPlayerEntity player) {
        ItemStack sight = SightLink.held(player);
        if (sight == null) return; // the key only does anything while the sight is held
        Resolved resolved = resolve(player, sight);
        if (resolved.problem() != null) {
            player.sendMessage(Text.literal(resolved.problem().message()), true);
            return;
        }
        ServerWorld world = resolved.world();
        CbcBridge.Outcome outcome = CbcBridge.reference(world, resolved.mount());
        if (!outcome.isOk()) {
            player.sendMessage(Text.literal("Probes: " + outcome.error()), true);
            return;
        }
        MinecraftServer server = player.getServer();
        MagazineStore store = MagazineStore.get(server);
        long now = server.getOverworld().getTime();
        DesignatorTier tier = DesignatorStack.tier(sight);
        ProbeMagazine magazine = store.magazine(player.getUuid(), tier.capacity(), now);
        magazine.setCapacity(tier.capacity(), now);
        store.markDirty();

        String key = outcome.snapshot().input().mountKey();
        if (magazine.probes() < 1) {
            player.sendMessage(Text.literal("Magazine empty. Next probe in "
                + Math.max(1, (int) Math.ceil(magazine.ticksUntilNextProbe() / 20.0)) + " s."), true);
            return;
        }
        int room = ProbeSalvoManager.MAX_PROBES_PER_MOUNT - ProbeRuntime.manager(world).activeCount(key);
        int count = Math.min(magazine.probes(), room);
        String text;
        if (count < 1) {
            text = "Probes still in flight.";
        } else {
            BandedLaunch.Outcome launch = BandedLaunch.launch(world, outcome.snapshot(), count);
            if (launch.kind() == BandedLaunch.Kind.LAUNCHED) {
                magazine.tryConsume(launch.probes(), now);
                store.markDirty();
                text = "Salvo of " + launch.probes() + " launched across the range bands"
                    + (Double.isNaN(launch.groundHeight()) ? " (ground unknown, muzzle level assumed)"
                        : String.format(" (ground %+.1f vs muzzle)", launch.altitude()))
                    + ". Magazine " + magazine.probes() + "/" + magazine.capacity() + ".";
            } else {
                text = switch (launch.kind()) {
                    case NO_RANGE -> "No usable probe range for this cannon and charge.";
                    case COOLDOWN -> "Probes cooling down.";
                    case ACTIVE_LIMIT -> "Probes still in flight.";
                    default -> "Invalid probe count.";
                };
            }
        }
        player.sendMessage(Text.literal(text), true);
        send(player, compute(player, sight));
        sendResultsIfChanged(player, sight, player.getServer().getTicks());
    }
}
