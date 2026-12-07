// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import java.util.List;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.bands.BandAllocation;
import dev.CAOproject.artilleryoptics.bands.BandPlanner;
import dev.CAOproject.artilleryoptics.bands.RangeBand;
import dev.CAOproject.artilleryoptics.bands.TerrainReference;
import dev.CAOproject.artilleryoptics.integration.ProbeRuntime;
import dev.CAOproject.artilleryoptics.integration.TerrainSampler;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.minecraft.server.world.ServerWorld;

/**
 * One banded probe salvo, planned and launched: reads the ground height around the cannon, plans the five range bands
 * against that landing plane (not the muzzle's own height), launches, and logs the plan. Used by the Designator's launch
 * key and by the debug command's default mode. It does not touch the player's magazine. NOT compiled or tested through
 * Loom yet; the planning it calls (BandPlanner, TerrainReference) is unit-tested.
 */
public final class BandedLaunch {
    public enum Kind { LAUNCHED, NO_RANGE, COOLDOWN, ACTIVE_LIMIT, INVALID }

    /** {@code altitude} is the landing plane relative to the muzzle; {@code groundHeight} is NaN when the terrain was unknown. */
    public record Outcome(Kind kind, int probes, double altitude, double groundHeight) {}

    private BandedLaunch() {}

    public static Outcome launch(ServerWorld world, CbcBridge.Snapshot snapshot, int count) {
        double speed = snapshot.input().chargePowerAsLaunchSpeed();
        Vec3d muzzle = snapshot.input().muzzlePosition();
        double ground = TerrainSampler.referenceGroundHeight(world, muzzle);
        double altitude = TerrainReference.altitudeRelativeToMuzzle(ground, muzzle.y());
        BandPlanner.Envelope envelope = BandPlanner.envelope(snapshot.input().ballisticProfile(), speed,
            snapshot.minElevationDegrees(), snapshot.maxElevationDegrees(), altitude);
        List<BandPlanner.PlannedProbe> plan = BandPlanner.plan(snapshot.input().ballisticProfile(), speed, envelope,
            BandAllocation.automatic(count));
        if (plan.isEmpty()) return new Outcome(Kind.NO_RANGE, 0, altitude, ground);

        double[] elevations = new double[plan.size()];
        int[] bands = new int[plan.size()];
        double[] targets = new double[plan.size()];
        for (int i = 0; i < plan.size(); i++) {
            elevations[i] = plan.get(i).elevationDegrees();
            bands[i] = plan.get(i).band().ordinal();
            targets[i] = plan.get(i).targetRange();
        }
        ProbeSalvoManager.LaunchResult result = ProbeRuntime.manager(world)
            .launchPlanned(snapshot.input(), elevations, bands, targets, world.getTime());
        if (result != ProbeSalvoManager.LaunchResult.LAUNCHED) {
            Kind kind = switch (result) {
                case COOLDOWN -> Kind.COOLDOWN;
                case ACTIVE_LIMIT -> Kind.ACTIVE_LIMIT;
                default -> Kind.INVALID;
            };
            return new Outcome(kind, 0, altitude, ground);
        }
        logPlan(world, snapshot, envelope, plan, ground);
        return new Outcome(Kind.LAUNCHED, plan.size(), altitude, ground);
    }

    /** Diagnostic log of one banded salvo: the envelope and landing plane, then every probe's band, intended range and launch parameters. */
    private static void logPlan(ServerWorld world, CbcBridge.Snapshot snapshot, BandPlanner.Envelope envelope,
                                List<BandPlanner.PlannedProbe> plan, double ground) {
        String key = snapshot.input().mountKey();
        double speed = snapshot.input().chargePowerAsLaunchSpeed();
        Vec3d muzzle = snapshot.input().muzzlePosition();
        double hl = Math.hypot(snapshot.input().boreDirection().x(), snapshot.input().boreDirection().z());
        double hx = hl < 1.0e-9 ? 0.0 : snapshot.input().boreDirection().x() / hl;
        double hz = hl < 1.0e-9 ? 1.0 : snapshot.input().boreDirection().z() / hl;
        double planeY = muzzle.y() + envelope.altitude();
        StringBuilder edges = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            edges.append(String.format("%s%.1f", i == 0 ? "" : ", ", envelope.bandStart(RangeBand.of(i))));
        }
        edges.append(String.format(", %.1f", envelope.maxRange()));
        ArtilleryOptics.LOGGER.info("[bands] plan for {}: speed {} b/t, cannon limits {} to {} deg, landing plane y {} (ground reference {}, {} blocks vs muzzle), envelope {} range {}..{} (peak {} deg, lowest {} deg), band edges [{}], muzzle ({}, {}, {}), heading ({}, {})",
            key, String.format("%.3f", speed), String.format("%.1f", snapshot.minElevationDegrees()),
            String.format("%.1f", snapshot.maxElevationDegrees()), String.format("%.2f", planeY),
            Double.isNaN(ground) ? "unknown, muzzle level used" : String.format("%.1f", ground),
            String.format("%+.2f", envelope.altitude()), envelope.usable() ? "usable" : "NOT usable",
            String.format("%.1f", envelope.minRange()), String.format("%.1f", envelope.maxRange()),
            String.format("%.2f", envelope.peakElevation()), String.format("%.2f", envelope.minElevation()), edges,
            String.format("%.2f", muzzle.x()), String.format("%.2f", muzzle.y()), String.format("%.2f", muzzle.z()),
            String.format("%.3f", hx), String.format("%.3f", hz));
        List<ProbeFlight> flights = ProbeRuntime.manager(world).probes(key);
        List<ProbeFlight> launched = flights.subList(Math.max(0, flights.size() - plan.size()), flights.size());
        int[] seen = new int[5];
        int[] sizes = new int[5];
        for (BandPlanner.PlannedProbe p : plan) sizes[p.band().ordinal()]++;
        for (int i = 0; i < plan.size() && i < launched.size(); i++) {
            BandPlanner.PlannedProbe p = plan.get(i);
            int band = p.band().ordinal();
            seen[band]++;
            ArtilleryOptics.LOGGER.info("[bands] probe #{} band {} ({}/{}) intended range {} elevation {} deg, predicted landing on the plane ({}, {}, {})",
                launched.get(i).id(), p.band().label(), seen[band], sizes[band], String.format("%.1f", p.targetRange()),
                String.format("%.2f", p.elevationDegrees()), String.format("%.1f", muzzle.x() + hx * p.targetRange()),
                String.format("%.2f", planeY), String.format("%.1f", muzzle.z() + hz * p.targetRange()));
        }
    }
}
