// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.Ballistics;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

public final class SolutionSelfTest {
    private SolutionSelfTest() {}

    private static final BallisticProfile HE = new BallisticProfile(-0.05, 0.01, false, 1, 1);
    private static final BallisticProfile VACUUM = new BallisticProfile(-0.05, 0.0, false, 1, 1);
    private static final Vec3d MUZZLE = new Vec3d(0, 100, 0);

    public static void main(String[] args) {
        testTimeToAltitude();
        testBearing();
        testBothBranches();
        testTerrainPlane();
        testLimits();
        testStatuses();
        testFormat();
        testCompact();
        System.out.println("Firing solutions: all self-tests passed.");
    }

    private static void testTimeToAltitude() {
        // Vacuum, level: t = 2 vy / g exactly (the integrator is exact for constant acceleration).
        double v = 8.0, e = 30.0;
        double expected = 2.0 * v * Math.sin(Math.toRadians(e)) / 0.05;
        check(Math.abs(Ballistics.timeToAltitude(VACUUM, v, e, 0.0) - expected) < 1.0e-6, "vacuum flight time");
        check(Ballistics.timeToAltitude(VACUUM, v, e, -20.0) > expected, "ground below the muzzle takes longer");
        check(Ballistics.timeToAltitude(VACUUM, v, 0.0, 0.0) < 0 && Ballistics.timeToAltitude(VACUUM, 0.0, 30.0, 0.0) < 0, "no answer without an upward launch or speed");
        check(Ballistics.timeToAltitude(HE, v, 30.0, 0.0) < expected, "drag shortens the flight here");
    }

    private static void testBearing() {
        Vec3d o = new Vec3d(10, 64, 10);
        check(near(FiringSolver.bearing(o, new Vec3d(10, 64, -90)), 0) && near(FiringSolver.bearing(o, new Vec3d(110, 64, 10)), 90)
            && near(FiringSolver.bearing(o, new Vec3d(10, 64, 110)), 180) && near(FiringSolver.bearing(o, new Vec3d(-90, 64, 10)), 270), "compass bearings");
    }

    private static Vec3d at(double distance, double y) { return new Vec3d(distance, y, 0); }

    private static void testBothBranches() {
        SolveResult r = FiringSolver.solve(HE, 8.0, -30, 60, 1.0, MUZZLE, at(400, 100));
        check(r.solved() && r.solutions().size() == 2, "a 400 block target has a low and a high solution");
        FiringSolution low = r.solutions().get(0), high = r.solutions().get(1);
        check(low.branch() == FiringSolution.Branch.LOW && high.branch() == FiringSolution.Branch.HIGH && low.elevationDegrees() < high.elevationDegrees(), "ordered low then high");
        for (FiringSolution s : r.solutions()) {
            check(Math.abs(Ballistics.rangeToAltitude(HE, 8.0, s.elevationDegrees(), 0.0) - 400.0) < 0.05, s.branch() + " reaches the target with the real physics");
            check(s.flightTicks() > 0 && Math.abs(s.flightSeconds() - s.flightTicks() / 20.0) < 1e-12, "flight time present");
            check(Math.abs(s.lateralScatterBlocks() - 400.0 * Math.tan(Math.toRadians(1.0))) < 1e-9, "scatter scales with distance");
        }
        check(high.flightTicks() > low.flightTicks(), "the lofted shot takes longer");
        SolveResult flatOnly = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(300, 100));
        check(flatOnly.solved() && flatOnly.solutions().size() == 1 && flatOnly.solutions().get(0).branch() == FiringSolution.Branch.LOW,
            "at 300 the 60 degree limit (range 348.8) leaves only the low solution");
        check(near(r.bearingDegrees(), 90.0) && r.altitude() == 0.0, "bearing and plane reported");
    }

    private static void testTerrainPlane() {
        SolveResult r = FiringSolver.solve(HE, 8.0, -30, 60, 0.5, MUZZLE, at(300, 85));
        check(r.solved() && near(r.altitude(), -15.0), "target 15 below the muzzle");
        for (FiringSolution s : r.solutions()) {
            check(Math.abs(Ballistics.rangeToAltitude(HE, 8.0, s.elevationDegrees(), -15.0) - 300.0) < 0.05, "reaches the lower plane");
        }
        double level = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(300, 100)).solutions().get(0).elevationDegrees();
        check(r.solutions().get(0).elevationDegrees() < level, "a lower target needs a flatter shot");
    }

    private static void testLimits() {
        SolveResult capped = FiringSolver.solve(HE, 8.0, -30, 30, 0, MUZZLE, at(300, 100));
        check(capped.solved() && capped.solutions().stream().allMatch(s -> s.elevationDegrees() <= 30.0 + 1e-9), "never above the cannon's limit");
        SolveResult floor = FiringSolver.solve(HE, 8.0, 10, 60, 0, MUZZLE, at(300, 100));
        check(floor.solutions().stream().allMatch(s -> s.elevationDegrees() >= 10.0 - 1e-9), "never below the cannon's minimum");
        SolveResult near = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(430, 100));
        check(near.solved() && near.solutions().size() >= 1, "long target solvable");
        SolveResult peakOnly = FiringSolver.solve(HE, 8.0, -30, 30, 0, MUZZLE, at(300, 100));
        check(peakOnly.solutions().size() == 1 || peakOnly.solutions().get(0).branch() == FiringSolution.Branch.LOW, "a limit below the peak leaves only the low branch");
    }

    private static void testStatuses() {
        double max = Ballistics.levelRange(HE, 8.0, Ballistics.peakRangeElevation(HE, 8.0, 1, 60, 0.25));
        SolveResult far = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(max + 30, 100));
        check(far.status() == SolveResult.Status.MAY_BE_OOR && far.solved() && far.solutions().size() == 1 && far.maxRange() > 0 && far.minRange() > 0, "beyond estimated reach warns, still gives best elevation");
        SolveResult close = FiringSolver.solve(HE, 8.0, 10, 60, 0, MUZZLE, at(20, 100));
        check(close.status() == SolveResult.Status.TOO_CLOSE && close.solutions().isEmpty(), "inside the minimum range");
        check(FiringSolver.solve(HE, 0.0, -30, 60, 0, MUZZLE, at(300, 100)).status() == SolveResult.Status.INVALID_INPUT, "no speed");
        check(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, MUZZLE).status() == SolveResult.Status.INVALID_INPUT, "target on the muzzle");
        check(FiringSolver.solve(HE, 8.0, -30, 0, 0, MUZZLE, at(300, 100)).status() == SolveResult.Status.NO_USABLE_ELEVATION, "a cannon that cannot raise at all, level target");
        SolveResult down = FiringSolver.solve(HE, 16.0, -30, 60, 0, MUZZLE, at(129, 95));
        check(down.solved() && down.solutions().get(0).elevationDegrees() < 0.0, "a close target below the muzzle uses depression");
        check(Math.abs(Ballistics.rangeToAltitude(HE, 16.0, down.solutions().get(0).elevationDegrees(), -5.0) - 129.0) < 0.05, "and reaches it");
        for (double dy : new double[] {-20, -5, 0, 1, 5, 10, 20}) {
            SolveResult r200 = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(200, 100 + dy));
            check(r200.solved() && !r200.solutions().isEmpty(), "200 blocks is never too close, dy " + dy);
            FiringSolution s = r200.solutions().get(0);
            check(Math.abs(Ballistics.atDistance(HE, 8.0, s.elevationDegrees(), 200)[0] - dy) < 0.05 && s.flightTicks() > 0, "passes through the target, dy " + dy);
        }
        check(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(300, 900)).status() == SolveResult.Status.NO_USABLE_ELEVATION, "a plane above everything the shell reaches");
    }

    private static void testFormat() {
        var both = SolutionFormat.lines(FiringSolver.solve(HE, 8.0, -30, 60, 1.0, MUZZLE, at(400, 100)));
        check(both.get(0).contains("distance 400.0") && both.get(0).contains("bearing 090.0"), "header has distance and bearing");
        check(both.stream().anyMatch(l -> l.startsWith("LOW ")) && both.stream().anyMatch(l -> l.startsWith("HIGH")), "both branches printed");
        var flat = SolutionFormat.lines(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(300, 100)));
        check(flat.stream().anyMatch(l -> l.startsWith("No high solution")), "missing high branch is explained");
        var far = SolutionFormat.lines(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(900, 100)));
        check(far.get(1).contains("MAY BE OOR"), "may-be-OOR wording");
        var bad = SolutionFormat.lines(FiringSolver.solve(HE, 0.0, -30, 60, 0, MUZZLE, at(300, 100)));
        check(bad.get(0).contains("--") && bad.get(1).startsWith("INVALID"), "unknown reach prints --, never zero");
    }

    private static void testCompact() {
        var both = SolutionFormat.compact(FiringSolver.solve(HE, 8.0, -30, 60, 1.0, MUZZLE, at(400, 100)));
        check(both.get(0).equals("DIST 400.0  BRG 090.0  DY +0"), "compact header: " + both.get(0));
        check(both.get(1).startsWith("LOW ") && both.get(2).startsWith("HIGH") && both.get(both.size() - 1).equals("ESTIMATED"), "both branches then ESTIMATED");
        var flat = SolutionFormat.compact(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(300, 100)));
        check(flat.stream().anyMatch(l -> l.startsWith("HIGH NONE")), "missing high branch is said, not hidden");
        check(SolutionFormat.compact(FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, at(900, 100))).get(1).startsWith("MAY BE OOR  EST MAX "), "may be out of range");
        check(SolutionFormat.compact(FiringSolver.solve(HE, 8.0, 10, 60, 0, MUZZLE, at(20, 100))).get(1).startsWith("TOO CLOSE  MIN "), "too close");
        for (String l : both) check(l.length() <= 34, "short enough for the panel: " + l);
        var bad = SolutionFormat.compact(FiringSolver.solve(HE, 0.0, -30, 60, 0, MUZZLE, at(300, 100)));
        check(bad.get(1).equals("INVALID INPUT"), "invalid input");
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1.0e-9; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
