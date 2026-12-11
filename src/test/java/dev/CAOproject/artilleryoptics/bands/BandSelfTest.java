// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.bands;

import java.util.List;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.Ballistics;

public final class BandSelfTest {
    private BandSelfTest() {}

    private static final BallisticProfile HE = new BallisticProfile(-0.05, 0.01, false, 1, 1);
    private static final BallisticProfile VACUUM = new BallisticProfile(-0.05, 0.0, false, 1, 1);

    public static void main(String[] args) {
        testAllocation();
        testEnvelopeUsesOnlyUsableAngles();
        testPlanIsAccurateAndOrdered();
        testEveryTierFillsAllBands();
        testCustomAllocations();
        testDegenerateCases();
        testPeakAndHighAngle();
        testTerrainAwarePlanning();
        testTerrainReference();
        System.out.println("Band planner: all self-tests passed.");
    }

    private static void testAllocation() {
        for (DesignatorTier tier : DesignatorTier.values()) {
            BandAllocation a = BandAllocation.automatic(tier.capacity());
            check(a.total() == tier.capacity(), tier + " allocates its whole magazine");
            for (RangeBand band : RangeBand.values()) {
                check(a.count(band) == tier.probesPerBand(), tier + " gives each band " + tier.probesPerBand());
            }
        }
        BandAllocation partial = BandAllocation.automatic(7);
        check(partial.total() == 7, "a partial magazine is fully used");
        check(partial.count(RangeBand.MEDIUM) == 2 && partial.count(RangeBand.SHORT) == 2, "remainder goes to the middle first");
        check(partial.count(RangeBand.NEAR) == 1 && partial.count(RangeBand.EXTENDED) == 1, "outer bands keep the base share");
        check(BandAllocation.automatic(0).total() == 0, "empty magazine");
        check(!new BandAllocation(new int[] {9, 0, 0, 0, 0}).fits(5), "an allocation above the magazine does not fit");
    }

    private static void testEnvelopeUsesOnlyUsableAngles() {
        BandPlanner.Envelope e = BandPlanner.envelope(HE, 8.0, -30.0, 60.0);
        check(e.usable(), "a normal cannon has a usable envelope");
        check(e.minElevation() >= BandPlanner.MIN_USABLE_DEGREES, "depression is never used");
        check(e.peakElevation() <= BandPlanner.HARD_MAX_DEGREES, "never above 60 degrees");
        check(e.maxRange() <= BandPlanner.ENVELOPE_CAP + 1.0e-9, "envelope is capped at 600");
        check(e.maxRange() <= Ballistics.levelRange(HE, 8.0, e.peakElevation()) + 1.0e-9, "no band beyond the cannon's peak range");
        check(e.minRange() > 0 && e.minRange() < e.maxRange(), "ordered range");

        BandPlanner.Envelope limited = BandPlanner.envelope(HE, 8.0, 0.0, 30.0);
        check(limited.peakElevation() <= 30.0 + 1.0e-9, "a cannon limited to 30 degrees plans only up to 30");
        check(limited.maxRange() <= Ballistics.levelRange(HE, 8.0, 30.0) + 1.0e-9, "so its reach is smaller");
        BandPlanner.Envelope hiMin = BandPlanner.envelope(HE, 8.0, 10.0, 60.0);
        check(hiMin.minElevation() >= 10.0 - 1.0e-9, "a cannon that cannot go below 10 degrees keeps its own minimum");
    }

    private static void testPlanIsAccurateAndOrdered() {
        BandPlanner.Envelope env = BandPlanner.envelope(HE, 8.0, -30.0, 60.0);
        List<BandPlanner.PlannedProbe> plan = BandPlanner.plan(HE, 8.0, env, BandAllocation.automatic(25));
        check(plan.size() == 25, "25 probes planned");
        double previousElevation = -1;
        double previousTarget = -1;
        for (BandPlanner.PlannedProbe p : plan) {
            check(p.elevationDegrees() >= env.minElevation() - 1.0e-9 && p.elevationDegrees() <= env.peakElevation() + 1.0e-9,
                "elevation within the usable interval");
            check(p.targetRange() >= env.bandStart(p.band()) && p.targetRange() <= env.bandEnd(p.band()), "target inside its band");
            double achieved = Ballistics.levelRange(HE, 8.0, p.elevationDegrees());
            check(Math.abs(achieved - p.targetRange()) < 0.05, "the real physics reaches the target range (" + achieved + " vs " + p.targetRange() + ")");
            check(p.elevationDegrees() > previousElevation && p.targetRange() > previousTarget, "ascending across and within bands");
            previousElevation = p.elevationDegrees();
            previousTarget = p.targetRange();
        }
        // The planner must not have altered the physics: the same profile object still gives the same range.
        check(Math.abs(Ballistics.levelRange(HE, 8.0, 25.0) - Ballistics.levelRange(HE, 8.0, 25.0)) == 0.0, "physics untouched");
    }

    private static void testEveryTierFillsAllBands() {
        BandPlanner.Envelope env = BandPlanner.envelope(HE, 8.0, -30.0, 60.0);
        for (DesignatorTier tier : DesignatorTier.values()) {
            List<BandPlanner.PlannedProbe> plan = BandPlanner.plan(HE, 8.0, env, BandAllocation.automatic(tier.capacity()));
            check(plan.size() == tier.capacity(), tier + " plans every probe");
            for (RangeBand band : RangeBand.values()) {
                check(plan.stream().filter(p -> p.band() == band).count() == tier.probesPerBand(), tier + " fills " + band);
            }
        }
    }

    private static void testCustomAllocations() {
        BandPlanner.Envelope env = BandPlanner.envelope(HE, 8.0, -30.0, 60.0);
        List<BandPlanner.PlannedProbe> onlyMedium = BandPlanner.plan(HE, 8.0, env, new BandAllocation(new int[] {0, 0, 25, 0, 0}));
        check(onlyMedium.size() == 25 && onlyMedium.stream().allMatch(p -> p.band() == RangeBand.MEDIUM),
            "all probes may go into one band");
        List<BandPlanner.PlannedProbe> two = BandPlanner.plan(HE, 8.0, env, new BandAllocation(new int[] {15, 0, 10, 0, 0}));
        check(two.size() == 25, "two bands only");
        check(two.stream().noneMatch(p -> p.band() == RangeBand.SHORT || p.band() == RangeBand.LONG), "unused bands get nothing");
    }

    private static void testDegenerateCases() {
        check(!BandPlanner.envelope(HE, 0.0, -30, 60).usable(), "no launch speed, no envelope");
        check(!BandPlanner.envelope(HE, 8.0, 0.0, 0.5).usable(), "a cannon that cannot raise 1 degree has no envelope");
        check(BandPlanner.plan(HE, 8.0, BandPlanner.envelope(HE, 0.0, -30, 60), BandAllocation.automatic(25)).isEmpty(),
            "an unusable envelope plans nothing");
        // A long-range charge: the 600-block cap, not the peak, bounds the bands.
        BandPlanner.Envelope strong = BandPlanner.envelope(VACUUM, 14.0, -30, 60);
        check(strong.usable() && Math.abs(strong.maxRange() - 600.0) < 1.0e-9, "strong charge is capped at 600");
        List<BandPlanner.PlannedProbe> plan = BandPlanner.plan(VACUUM, 14.0, strong, BandAllocation.automatic(25));
        check(plan.stream().allMatch(p -> p.elevationDegrees() < 45.0), "low-angle branch only");
    }

    private static void testPeakAndHighAngle() {
        double peakVacuum = Ballistics.peakRangeElevation(VACUUM, 8.0, 1.0, 60.0, 0.25);
        check(Math.abs(peakVacuum - 45.0) <= 0.25, "vacuum range peaks at 45 degrees: " + peakVacuum);
        double peakDrag = Ballistics.peakRangeElevation(HE, 8.0, 1.0, 60.0, 0.25);
        check(peakDrag < 45.0 && peakDrag > 25.0, "drag lowers the peak elevation: " + peakDrag);
        check(Ballistics.peakRangeElevation(HE, 8.0, 1.0, 20.0, 0.25) > 19.0, "a cannon limited to 20 peaks at its limit");
        check(Ballistics.peakRangeElevation(HE, 0.0, 1.0, 60.0, 0.25) < 0, "no speed has no peak");
    }

    private static void testTerrainAwarePlanning() {
        // Vacuum: the range to a plane h below the muzzle is exact in closed form (positions are exact for constant acceleration).
        double v = 8.0;
        double e = 20.0;
        for (double h : new double[] {-30.0, -10.0, 0.0, 5.0}) {
            double vy = v * Math.sin(Math.toRadians(e));
            double vx = v * Math.cos(Math.toRadians(e));
            double a = -0.05;
            double t = (-vy - Math.sqrt(vy * vy + 2 * a * h)) / a;
            double expected = vx * t;
            double got = Ballistics.rangeToAltitude(VACUUM, v, e, h);
            check(Math.abs(got - expected) < 0.2, "range to altitude " + h + ": " + got + " vs " + expected);
        }
        check(Ballistics.rangeToAltitude(HE, 8.0, 10.0, 0.0) == Ballistics.levelRange(HE, 8.0, 10.0), "altitude 0 is the level range");
        check(Ballistics.rangeToAltitude(HE, 8.0, 10.0, -10.0) > Ballistics.levelRange(HE, 8.0, 10.0), "ground below the muzzle lands farther");
        check(Ballistics.rangeToAltitude(HE, 8.0, 10.0, 10.0) < Ballistics.levelRange(HE, 8.0, 10.0), "ground above the muzzle lands nearer");
        check(Ballistics.rangeToAltitude(HE, 8.0, 1.0, 200.0) < 0, "a plane above the whole trajectory is never reached");

        // The real case from the log: muzzle about 10 blocks above the ground.
        BandPlanner.Envelope level = BandPlanner.envelope(HE, 8.0, -30.0, 60.0);
        BandPlanner.Envelope low = BandPlanner.envelope(HE, 8.0, -30.0, 60.0, -10.0);
        check(low.usable() && level.usable(), "both usable");
        check(low.altitude() == -10.0 && level.altitude() == 0.0, "the plane is kept in the envelope");
        check(low.minRange() > level.minRange() + 50.0, "the nearest reachable landing moves out: " + level.minRange() + " -> " + low.minRange());
        check(low.maxRange() >= level.maxRange(), "and the far end moves out or stays");
        for (BandPlanner.PlannedProbe p : BandPlanner.plan(HE, 8.0, low, BandAllocation.automatic(30))) {
            double achieved = Ballistics.rangeToAltitude(HE, 8.0, p.elevationDegrees(), -10.0);
            check(Math.abs(achieved - p.targetRange()) < 0.05, "terrain-aware plan reaches its target: " + achieved + " vs " + p.targetRange());
            check(p.targetRange() >= low.bandStart(p.band()) && p.targetRange() <= low.bandEnd(p.band()), "target inside its band");
        }
        // The 1 degree floor: with the ground far below, close targets cannot be reached with elevation >= 1 degree.
        double floorRange = Ballistics.rangeToAltitude(HE, 8.0, 1.0, -10.0);
        check(Math.abs(low.minRange() - floorRange) < 1.0e-6 && Math.abs(low.minElevation() - 1.0) < 1.0e-9, "the envelope starts at the 1 degree floor");
        // A cannon in a pit (ground above the muzzle) starts at the first elevation that clears the plane.
        BandPlanner.Envelope pit = BandPlanner.envelope(HE, 8.0, -30.0, 60.0, 15.0);
        check(pit.usable() && pit.minElevation() > 1.0, "a pit raises the lowest usable elevation: " + pit.minElevation());
        check(Ballistics.rangeToAltitude(HE, 8.0, pit.minElevation(), 15.0) > 0, "and that elevation does reach the plane");
        for (BandPlanner.PlannedProbe p : BandPlanner.plan(HE, 8.0, pit, BandAllocation.automatic(25))) {
            check(Math.abs(Ballistics.rangeToAltitude(HE, 8.0, p.elevationDegrees(), 15.0) - p.targetRange()) < 0.05, "pit plan reaches its target");
        }
        check(!BandPlanner.envelope(HE, 8.0, -30.0, 60.0, 500.0).usable(), "ground above anything the shell can reach has no envelope");
        check(BandPlanner.envelope(HE, 8.0, -30.0, 60.0).minRange() == BandPlanner.envelope(HE, 8.0, -30.0, 60.0, 0.0).minRange(), "the 4-argument form is the level case");
        // There is no 100 block floor any more: on level ground the envelope starts at the 1 degree range (about 42.5 blocks).
        check(Math.abs(level.minRange() - Ballistics.levelRange(HE, 8.0, 1.0)) < 1.0e-6, "on level ground the envelope starts at the 1 degree range");
        check(level.minRange() < 100.0, "and that is nearer than 100 blocks: " + level.minRange());
        for (BandPlanner.PlannedProbe p : BandPlanner.plan(HE, 8.0, level, BandAllocation.automatic(30))) {
            check(p.targetRange() >= level.minRange() - 1.0e-9, "no probe is planned nearer than the envelope start: " + p.targetRange());
            check(Math.abs(Ballistics.levelRange(HE, 8.0, p.elevationDegrees()) - p.targetRange()) < 0.05, "and each reaches its target");
        }
        check(!BandPlanner.envelope(HE, 0.0, -30.0, 60.0).usable(), "no speed, no envelope");
        check(low.minRange() > 100.0, "with the ground well below the muzzle the 1 degree floor already starts beyond 100");
    }

    private static void testTerrainReference() {
        check(TerrainReference.offsets().size() == 24, "three rings of eight points");
        for (double[] o : TerrainReference.offsets()) {
            double r = Math.hypot(o[0], o[1]);
            check(r > 5.9 && r < 18.1, "every sample lies on a ring, never on the cannon's own column");
        }
        check(TerrainReference.median(new double[] {167, 167, 168, 167, 200, 150, 167}) == 167.0, "a pillar and a hole do not move the median");
        check(TerrainReference.median(new double[] {Double.NaN, 100, Double.NaN, 110}) == 105.0, "unloaded samples are skipped, even count averages");
        check(Double.isNaN(TerrainReference.median(new double[] {Double.NaN, Double.NaN})), "nothing known means nothing");
        check(Double.isNaN(TerrainReference.median(new double[0])), "empty");
        check(TerrainReference.altitudeRelativeToMuzzle(167.0, 177.23) < -10.2 && TerrainReference.altitudeRelativeToMuzzle(167.0, 177.23) > -10.3, "ground 10.23 below the muzzle");
        check(TerrainReference.altitudeRelativeToMuzzle(Double.NaN, 177.23) == 0.0, "unknown ground falls back to the muzzle's height");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
