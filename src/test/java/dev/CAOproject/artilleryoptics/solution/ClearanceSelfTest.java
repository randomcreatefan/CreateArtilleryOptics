// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import java.util.List;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

public final class ClearanceSelfTest {
    private ClearanceSelfTest() {}

    private static final BallisticProfile HE = new BallisticProfile(-0.05, 0.01, false, 1, 1);
    private static final Vec3d MUZZLE = new Vec3d(0.5, 100, 0.5);

    public static void main(String[] args) {
        // Target 400 blocks east on level ground: low and high branches both exist.
        SolveResult r = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, new Vec3d(400.5, 100, 0.5));
        check(r.solutions().size() == 2, "two branches");
        TerrainHeights none = (x, z) -> Double.NaN;
        List<Clearance.Checked> open = Clearance.checkAll(HE, 8.0, MUZZLE, r, none);
        check(open.get(0).clearance().status() == Clearance.Status.NO_DATA, "no probed terrain: NO_DATA, never assumed clear");
        check(Clearance.choose(open).solution().branch() == FiringSolution.Branch.LOW, "no data: the low branch stays the default");

        // A probed ridge 150 blocks out, 40 above the muzzle (the flat arc peaks near 30 over it there): the flat arc cannot clear it, the lofted one can.
        TerrainHeights ridge = (x, z) -> (x >= 148 && x <= 152 && z == 0) ? 140.0 : Double.NaN;
        List<Clearance.Checked> blocked = Clearance.checkAll(HE, 8.0, MUZZLE, r, ridge);
        Clearance.Result low = blocked.get(0).clearance(), high = blocked.get(1).clearance();
        check(low.status() == Clearance.Status.BLOCKED, "flat arc is blocked by the probed ridge");
        check(low.blockedAtDistance() >= 147 && low.blockedAtDistance() <= 153, "blocked at the ridge");
        check(high.status() == Clearance.Status.CLEAR, "lofted arc clears it");
        Clearance.Checked pick = Clearance.choose(blocked);
        check(pick != null && pick.solution().branch() == FiringSolution.Branch.HIGH, "aims over the mountain with HIGH");

        // The same ridge unobserved (NaN) blocks nothing: only probed terrain counts.
        check(Clearance.choose(Clearance.checkAll(HE, 8.0, MUZZLE, r, none)).solution().branch() == FiringSolution.Branch.LOW, "unprobed ridge ignored");

        // A ridge too tall for both arcs: nothing is chosen.
        TerrainHeights wall = (x, z) -> (x >= 148 && x <= 152 && z == 0) ? 1000.0 : Double.NaN;
        check(Clearance.choose(Clearance.checkAll(HE, 8.0, MUZZLE, r, wall)) == null, "every arc blocked: no choice");

        // Margins: terrain right at the muzzle or right at the target does not block.
        TerrainHeights nearMuzzle = (x, z) -> (x >= 0 && x <= 2 && z == 0) ? 500.0 : Double.NaN;
        check(Clearance.check(HE, 8.0, r.solutions().get(0).elevationDegrees(), MUZZLE, r.bearingDegrees(), 400, 0, nearMuzzle).status() != Clearance.Status.BLOCKED, "start margin");
        TerrainHeights atTarget = (x, z) -> (x >= 398 && x <= 401 && z == 0) ? 500.0 : Double.NaN;
        check(Clearance.check(HE, 8.0, r.solutions().get(0).elevationDegrees(), MUZZLE, r.bearingDegrees(), 400, 0, atTarget).status() != Clearance.Status.BLOCKED, "end margin");

        // Bearing is respected: a ridge due north does not block a shot to the east.
        TerrainHeights north = (x, z) -> (z <= -148 && z >= -152 && x == 0) ? 500.0 : Double.NaN;
        check(Clearance.check(HE, 8.0, r.solutions().get(0).elevationDegrees(), MUZZLE, 90.0, 400, 0, north).status() == Clearance.Status.NO_DATA, "other bearing unaffected");
        // And a due-north shot sees it (bearing 0 = -Z).
        SolveResult n = FiringSolver.solve(HE, 8.0, -30, 60, 0, MUZZLE, new Vec3d(0.5, 100, -399.5));
        TerrainHeights northRidge = (x, z) -> (z <= -148 && z >= -152 && x == 0) ? 140.0 : Double.NaN;
        check(Clearance.checkAll(HE, 8.0, MUZZLE, n, northRidge).get(0).clearance().status() == Clearance.Status.BLOCKED, "north shot blocked by a north ridge");

        // The panel verdict line: nothing to say when no probed column lies on the path or there are no solutions.
        check(Clearance.summary(open) == null, "no probed terrain: no summary line, the reply stays as before");
        check(Clearance.summary(List.of()) == null, "no solutions: no summary line");
        // With probed ground every arc gets a verdict, in the solver's order.
        String verdict = Clearance.summary(blocked);
        check(verdict != null && verdict.startsWith("PROBED:"), "summary names its source: probed ground only");
        check(verdict.contains("LOW BLOCKED@" + String.format(java.util.Locale.ROOT, "%.0f", low.blockedAtDistance()))
            && verdict.contains("HIGH CLEAR"), "blocked distance and the clear high arc are both reported");
        check(verdict.indexOf("LOW") < verdict.indexOf("HIGH"), "arcs stay in the solver's order (LOW then HIGH)");
        check(Clearance.summary(List.of(blocked.get(0))).contains("LOW BLOCKED@"), "a single blocked arc is still reported");
        String walled = Clearance.summary(Clearance.checkAll(HE, 8.0, MUZZLE, r, wall));
        check(walled.contains("LOW BLOCKED@") && walled.contains("HIGH BLOCKED@"), "every arc blocked: both verdicts shown");

        // Light cover near the target does not block (the shell detonates on it at the target), but mid-path cover does.
        TerrainHeights treed = (x, z) -> (x == 396 && z == 0) ? 107.0 : (x >= 393 && x <= 399 && z >= -2 && z <= 2) ? 100.0 : Double.NaN;
        List<Clearance.Checked> through = Clearance.checkAll(HE, 8.0, MUZZLE, r, treed);
        check(through.get(0).clearance().status() == Clearance.Status.CLEAR, "a tree 4 blocks short of the target is light cover, not a blocker");
        check(through.get(0).clearance().minorObstructions() == 1, "the light cover is counted");
        check(Clearance.choose(through) != null && Clearance.choose(through).solution().branch() == FiringSolution.Branch.LOW, "aims through near-target light cover with the low arc");
        TerrainHeights midTree = (x, z) -> (x == 200 && z == 0) ? 107.0 : (x >= 197 && x <= 203 && z >= -2 && z <= 2) ? 100.0 : Double.NaN;
        Clearance.Result over = Clearance.checkAll(HE, 8.0, MUZZLE, r, midTree).get(0).clearance();
        check(over.status() == Clearance.Status.CLEAR && over.minorObstructions() == 0, "a light rise far out is flown over by the arc, not excused as cover");
        TerrainHeights towerNear = (x, z) -> (x == 396 && z == 0) ? 140.0 : (x >= 393 && x <= 399 && z >= -2 && z <= 2) ? 100.0 : Double.NaN;
        check(Clearance.checkAll(HE, 8.0, MUZZLE, r, towerNear).get(0).clearance().status() == Clearance.Status.BLOCKED, "40 blocks of rise near the target is real terrain, not cover");
        TerrainHeights loneTree = (x, z) -> (x == 396 && z == 0) ? 107.0 : Double.NaN;
        check(Clearance.checkAll(HE, 8.0, MUZZLE, r, loneTree).get(0).clearance().status() == Clearance.Status.BLOCKED, "a tree with no known neighbours stays blocking: sparse data is conservative");
        System.out.println("Clearance: all self-tests passed.");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
