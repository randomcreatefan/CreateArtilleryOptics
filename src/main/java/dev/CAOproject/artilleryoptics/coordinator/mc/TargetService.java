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
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Coordinator target designation against its recorded terrain, with the clearance check choosing the LOW or HIGH arc.
 * Never loads chunks. The check runs once, when the target is designated. NOT compiled or tested through Loom yet.
 */
public final class TargetService {
    /** {@code ok} means there is an arc not blocked by known terrain; x, y, z and high are then the order to give. */
    public record Plan(boolean ok, String message, double x, double y, double z, boolean high,
                       double bearing, double elevation, double flightTicks) {}

    private TargetService() {}

    public static Plan plan(MinecraftServer server, Coordinator coordinator, CannonIdentity cannon, String text) {
        IntelligenceHistory history = HistoryStore.get(server).existing(HistoryStore.key(coordinator.id(), cannon.dimension()));
        TargetDesignation.Designated d = TargetDesignation.fromText(text,
            new HistoryTerrainHeights(history == null ? new IntelligenceHistory() : history));
        if (!d.ok()) return no(d.message());

        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return no("The cannon is not loaded.");
        }
        CbcBridge.Outcome outcome = CbcBridge.reference(world, mount);
        if (!outcome.isOk()) return no(outcome.error());
        CbcBridge.Snapshot s = outcome.snapshot();
        double x = d.x() + 0.5;
        double z = d.z() + 0.5;
        SolveResult r = FiringSolver.solve(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(), s.minElevationDegrees(),
            s.maxElevationDegrees(), s.maxScatterDegrees(), s.input().muzzlePosition(), new Vec3d(x, d.y(), z));
        if (!r.solved()) return no(d.message() + ": " + String.join("; ", SolutionFormat.compact(r)));
        List<Clearance.Checked> checked = Clearance.checkAll(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
            s.input().muzzlePosition(), r, new HistoryTerrainHeights(history == null ? new IntelligenceHistory() : history));
        Clearance.Checked chosen = Clearance.choose(checked);
        if (chosen == null) return no(d.message() + ": every arc is blocked by recorded terrain.");
        boolean high = chosen.solution().branch() == FiringSolution.Branch.HIGH;
        String clear = chosen.clearance().status() == Clearance.Status.CLEAR ? "clear of recorded terrain" : "no terrain data on the path";
        String warning = r.status() == SolveResult.Status.MAY_BE_OOR ? ", MAY BE OOR" : "";
        return new Plan(true, String.format(Locale.ROOT, "%s: %s arc, elevation %.2f, %s%s", d.message(), chosen.solution().branch(),
            chosen.solution().elevationDegrees(), clear, warning), x, d.y(), z, high,
            r.bearingDegrees(), chosen.solution().elevationDegrees(), chosen.solution().flightTicks());
    }

    private static Plan no(String message) { return new Plan(false, message, 0, 0, 0, false, 0, 0, Double.NaN); }
}
