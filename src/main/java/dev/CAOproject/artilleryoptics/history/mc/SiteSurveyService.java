// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history.mc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.bands.BandPlanner;
import dev.CAOproject.artilleryoptics.bands.TerrainReference;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorStore;
import dev.CAOproject.artilleryoptics.history.HistoryObservation;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityStore;
import dev.CAOproject.artilleryoptics.integration.TerrainSampler;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.recon.SiteSurvey;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * The automatic site survey (patch 0022b). Every cannon registered on a Coordinator, with a valid identity, in a loaded chunk, gets the
 * ground around it read into that Coordinator's intelligence history as SITE observations: a disc as wide as the cannon's own envelope
 * start (where the nearest probe can land), read one chunk per tick, nearest first, then a pause and another pass, so changes to a base
 * under construction show up within seconds. It only reads chunks that are already loaded (never loads one) and skips dimensions with a
 * ceiling. At most {@link #MAX_CHUNKS_PER_TICK_TOTAL} chunks per tick are read across all cannons. NOT compiled or tested through Loom
 * yet; the geometry (SiteSurvey) and the history rules are unit-tested.
 */
public final class SiteSurveyService {
    private static final int MAX_CHUNKS_PER_TICK_TOTAL = 8;

    private static final class State {
        SiteSurvey.Sweep sweep;
        long nextPassTick;
        int newVersions, amended;
    }

    private record Job(Coordinator coordinator, CannonIdentity cannon) {
        String key() { return coordinator.id() + "|" + cannon.format(); }
    }

    private static final Map<String, State> STATES = new LinkedHashMap<>();
    private static int rotate;

    private SiteSurveyService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SiteSurveyService::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.clear());
    }

    private static void tick(MinecraftServer server) {
        SiteSurveyConfig.Values cfg = SiteSurveyConfig.get();
        if (!cfg.enabled()) return;
        CannonIdentityStore identities = CannonIdentityStore.get(server);
        List<Job> jobs = new ArrayList<>();
        for (Coordinator coordinator : CoordinatorStore.get(server).registry().all()) {
            for (Registration registration : coordinator.registrations()) {
                if (identities.registry().isValid(registration.cannon())) jobs.add(new Job(coordinator, registration.cannon()));
            }
        }
        Set<String> live = new HashSet<>();
        for (Job job : jobs) live.add(job.key());
        STATES.keySet().retainAll(live);
        if (jobs.isEmpty()) return;

        long now = server.getOverworld().getTime();
        int budget = MAX_CHUNKS_PER_TICK_TOTAL;
        int n = jobs.size();
        for (int i = 0; i < n && budget > 0; i++) {
            Job job = jobs.get((rotate + i) % n);
            budget -= step(server, now, cfg, job, Math.min(cfg.chunksPerTick(), budget));
        }
        rotate = (rotate + 1) % n; // so a crowded server does not always starve the same cannons
    }

    /** Reads up to {@code allowance} chunks for one cannon; returns how many were spent. */
    private static int step(MinecraftServer server, long now, SiteSurveyConfig.Values cfg, Job job, int allowance) {
        CannonIdentity cannon = job.cannon();
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        if (world == null || world.getDimension().hasCeiling()) return 0; // under a ceiling the heightmap would read the roof
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return 0;

        State st = STATES.computeIfAbsent(job.key(), k -> new State());
        if (st.sweep != null && st.sweep.done()) {
            if (st.newVersions > 0 || st.amended > 0) {
                ArtilleryOptics.LOGGER.debug("[survey] {} pass done: {} new version(s), {} amended", job.key(), st.newVersions, st.amended);
            }
            st.sweep = null;
            st.newVersions = 0;
            st.amended = 0;
            st.nextPassTick = now + cfg.pauseTicks();
        }
        if (st.sweep == null) {
            if (now < st.nextPassTick) return 0;
            st.sweep = SiteSurvey.sweep(pos.getX() + 0.5, pos.getZ() + 0.5, radiusOf(world, pos, cfg));
        }

        HistoryStore histories = HistoryStore.get(server);
        IntelligenceHistory history = histories.history(HistoryStore.key(job.coordinator().id(), cannon.dimension()));
        SiteSurvey.Sweep sweep = st.sweep;
        int used = 0;
        boolean dirty = false;
        while (used < allowance && !sweep.done()) {
            int[] chunk = sweep.poll();
            used++;
            if (!world.isChunkLoaded(chunk[0], chunk[1])) continue;
            ColumnGrid grid = SiteSurvey.grid(chunk[0], chunk[1], sweep.centerX(), sweep.centerZ(), sweep.radius(), (x, z) -> topBlockY(world, x, z));
            if (SiteSurvey.knownColumns(grid) == 0) continue;
            for (IntelligenceHistory.Update u : history.record(new HistoryObservation(grid, now, Provenance.SITE, "site survey of " + cannon.format()))) {
                switch (u.kind()) {
                    case NEW_CELL, NEW_VERSION -> {
                        st.newVersions++;
                        dirty = true;
                        ArtilleryOptics.LOGGER.info("[survey] {} {} cell ({}, {}): {} v{} changed {} refined {}{}", job.coordinator().id(), cannon.dimension(),
                            u.cellX(), u.cellZ(), u.kind(), u.version(), u.changed(), u.refined(), u.discrepancy() ? " DISCREPANCY" : "");
                    }
                    case AMENDED -> {
                        st.amended++;
                        dirty = true;
                    }
                    default -> { }
                }
            }
        }
        if (dirty) histories.markDirty();
        return used;
    }

    /** Disc radius for this cannon: its envelope start (the same envelope a salvo would use), clamped; a default when it has none. */
    private static double radiusOf(ServerWorld world, BlockPos pos, SiteSurveyConfig.Values cfg) {
        if (world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount) {
            CbcBridge.Outcome outcome = CbcBridge.reference(world, mount);
            if (outcome.isOk()) {
                CbcBridge.Snapshot s = outcome.snapshot();
                Vec3d muzzle = s.input().muzzlePosition();
                double ground = TerrainSampler.referenceGroundHeight(world, muzzle);
                double altitude = TerrainReference.altitudeRelativeToMuzzle(ground, muzzle.y());
                BandPlanner.Envelope envelope = BandPlanner.envelope(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
                    s.minElevationDegrees(), s.maxElevationDegrees(), altitude);
                return SiteSurvey.radiusFor(envelope.usable(), envelope.minRange(), cfg.maxRadius());
            }
        }
        return SiteSurvey.radiusFor(false, 0.0, cfg.maxRadius());
    }

    private static int topBlockY(ServerWorld world, int x, int z) {
        int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z); // the y of the first free block above the surface
        return top > world.getBottomY() ? top - 1 : ColumnGrid.UNKNOWN;
    }
}
