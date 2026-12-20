// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.List;
import java.util.Locale;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.HistoryTerrainHeights;
import dev.CAOproject.artilleryoptics.coordinator.TargetDesignation;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.mc.HistoryStore;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.solution.Clearance;
import dev.CAOproject.artilleryoptics.solution.FiringSolution;
import dev.CAOproject.artilleryoptics.solution.FiringSolver;
import dev.CAOproject.artilleryoptics.solution.SolutionFormat;
import dev.CAOproject.artilleryoptics.solution.SolveResult;
import dev.CAOproject.artilleryoptics.solution.TerrainHeights;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Coordinator target designation against the real ground, with the clearance check choosing the LOW or HIGH arc.
 * Loads only the target's chunk. The check runs once, when the target is designated. NOT compiled or tested through Loom yet.
 */
public final class TargetService {
    /**
     * {@code ok} means there is an arc not blocked by known terrain; x, y, z and high are then the order to give.
     * {@code minorObstructions} is how many light obstructions the chosen arc passes through (0 when the plan failed): a bang
     * order on such an arc is the operator's explicit choice, so the callers offer an extra confirmation.
     */
    public record Plan(boolean ok, String message, double x, double y, double z, boolean high,
                       double bearing, double elevation, double flightTicks, int minorObstructions) {}

    /**
     * {@link #planFor}: {@code plan} is the order to give (ok false and a message when the cannon or the solution is missing); {@code clearance} is
     * how the stored arc fares against known terrain (null when there was no solution); {@code warning} is non-null only when the arc is BLOCKED
     * by known terrain or may be out of range. A warning does not stop the order: the caller decides.
     */
    public record Exact(Plan plan, Clearance.Status clearance, String warning) {}

    private TargetService() {}

    /**
     * Solves an explicit point (a punch card entry: the point is used as stored, no surface lookup) on the stored LOW or HIGH arc and checks that
     * arc against known terrain now. Unlike {@link #plan} it never swaps the arc: a blocked arc is reported, not replaced.
     */
    public static Exact planFor(MinecraftServer server, Coordinator coordinator, CannonIdentity cannon, double x, double y, double z, boolean high) {
        IntelligenceHistory history = HistoryStore.get(server).existing(HistoryStore.key(coordinator.id(), cannon.dimension()));
        TerrainHeights recorded = new HistoryTerrainHeights(history == null ? new IntelligenceHistory() : history);
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return failed("The cannon is not loaded.");
        }
        TerrainHeights ground = ground(world, recorded);
        CbcBridge.Outcome outcome = CbcBridge.solving(world, mount);
        if (!outcome.isOk()) return failed(outcome.error());
        CbcBridge.Snapshot s = outcome.snapshot();
        SolveResult r = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(), s.minElevationDegrees(),
            s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), new Vec3d(x, y, z));
        if (!r.solved()) return failed("No solution: " + String.join("; ", SolutionFormat.compact(r)));
        FiringSolution chosen = null;
        for (FiringSolution sol : r.solutions()) {
            if ((sol.branch() == FiringSolution.Branch.HIGH) == high) chosen = sol;
        }
        if (chosen == null) return failed("No " + (high ? "HIGH" : "LOW") + " solution for that target (the other arc exists or the limit prevents it)");
        Clearance.Result c = Clearance.check(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(), chosen.elevationDegrees(),
            s.input().muzzlePosition(), r.bearingDegrees(), r.horizontalDistance(), r.altitude(), ground);
        StringBuilder warning = new StringBuilder();
        if (c.status() == Clearance.Status.BLOCKED) {
            warning.append(String.format(Locale.ROOT, "%s arc BLOCKED %.0f blocks out (ground %.0f, shell %.0f)", chosen.branch(),
                c.blockedAtDistance(), c.terrainTop(), c.shellY()));
        }
        if (r.status() == SolveResult.Status.MAY_BE_OOR) {
            if (warning.length() > 0) warning.append("; ");
            warning.append("MAY BE OOR");
        }
        String clear = c.status() == Clearance.Status.CLEAR ? "clear of known ground"
            : c.status() == Clearance.Status.BLOCKED ? "blocked by known ground" : "no terrain data on the path";
        Plan plan = new Plan(true, String.format(Locale.ROOT, "%s arc, elevation %.2f, %s", chosen.branch(), chosen.elevationDegrees(), clear),
            x, y, z, high, r.bearingDegrees(), chosen.elevationDegrees(), chosen.flightTicks(), c.minorObstructions());
        return new Exact(plan, c.status(), warning.length() == 0 ? null : warning.toString());
    }

    private static Exact failed(String message) { return new Exact(no(message), null, null); }

    public static Plan plan(MinecraftServer server, Coordinator coordinator, CannonIdentity cannon, String text) {
        IntelligenceHistory history = HistoryStore.get(server).existing(HistoryStore.key(coordinator.id(), cannon.dimension()));
        TerrainHeights recorded = new HistoryTerrainHeights(history == null ? new IntelligenceHistory() : history);
        TargetDesignation.Parsed p = TargetDesignation.parse(text);
        if (!p.valid()) return no(p.problem());
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return no("The cannon is not loaded.");
        }
        TerrainHeights ground = ground(world, recorded);
        // The target's own ground is always read, loading (or generating) that one chunk if needed.
        if (!world.getDimension().hasCeiling()) world.getChunk(p.x() >> 4, p.z() >> 4);
        TargetDesignation.Designated d = TargetDesignation.designate(p.x(), p.z(), p.manualY(), ground);
        if (!d.ok()) return no(d.message());
        CbcBridge.Outcome outcome = CbcBridge.solving(world, mount);
        if (!outcome.isOk()) return no(outcome.error());
        CbcBridge.Snapshot s = outcome.snapshot();
        double x = d.x() + 0.5;
        double z = d.z() + 0.5;
        SolveResult r = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(), s.minElevationDegrees(),
            s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), new Vec3d(x, d.y(), z));
        if (!r.solved()) return no(d.message() + ": " + String.join("; ", SolutionFormat.compact(r)));
        List<Clearance.Checked> checked = Clearance.checkAll(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
            s.input().muzzlePosition(), r, ground);
        Clearance.Checked chosen = Clearance.choose(checked);
        if (chosen == null) {
            StringBuilder why = new StringBuilder(d.message());
            for (Clearance.Checked c : checked) {
                why.append(String.format(Locale.ROOT, ": %s blocked %.0f blocks out (ground %.0f, shell %.0f)", c.solution().branch(),
                    c.clearance().blockedAtDistance(), c.clearance().terrainTop(), c.clearance().shellY()));
            }
            if (checked.size() == 1) why.append("; there is no other arc within the elevation limits");
            return no(why.toString());
        }
        boolean high = chosen.solution().branch() == FiringSolution.Branch.HIGH;
        String clear = chosen.clearance().status() == Clearance.Status.CLEAR ? "clear of known ground" : "no terrain data on the path";
        if (chosen.clearance().minorObstructions() > 0) {
            clear += String.format(Locale.ROOT, " (through %d light obstruction(s))", chosen.clearance().minorObstructions());
        }
        String warning = r.status() == SolveResult.Status.MAY_BE_OOR ? ", MAY BE OOR" : "";
        return new Plan(true, String.format(Locale.ROOT, "%s: %s arc, elevation %.2f, %s%s", d.message(), chosen.solution().branch(),
            chosen.solution().elevationDegrees(), clear, warning), x, d.y(), z, high,
            r.bearingDegrees(), chosen.solution().elevationDegrees(), chosen.solution().flightTicks(),
            chosen.clearance().minorObstructions());
    }

    /** The real surface where the chunk is loaded, otherwise the Coordinator's record. Ceiling dimensions use the record only. */
    private static TerrainHeights ground(ServerWorld world, TerrainHeights recorded) {
        if (world.getDimension().hasCeiling()) return recorded;
        return (x, z) -> {
            if (!world.isChunkLoaded(x >> 4, z >> 4)) return recorded.topFace(x, z);
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            return top > world.getBottomY() ? top : Double.NaN;
        };
    }

    private static Plan no(String message) { return new Plan(false, message, 0, 0, 0, false, 0, 0, Double.NaN, 0); }
}
