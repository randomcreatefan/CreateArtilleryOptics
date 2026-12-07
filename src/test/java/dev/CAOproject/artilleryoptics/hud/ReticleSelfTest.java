// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class ReticleSelfTest {
    private ReticleSelfTest() {}

    public static void main(String[] args) {
        // 90 degree vertical field of view on a 1000 pixel tall screen: focal length 500 px, so one mil is 0.5 px.
        check(Math.abs(MilScale.pixelsPerMil(90.0, 1000.0) - 0.5) < 1.0e-9, "pixels per mil at 90 degrees");
        check(MilScale.pixelsPerMil(30.0, 1000.0) > MilScale.pixelsPerMil(90.0, 1000.0), "a narrower view magnifies");
        check(Math.abs(MilScale.pixelsPerMil(70.0, 540.0) - (270.0 / Math.tan(Math.toRadians(35.0)) / 1000.0)) < 1.0e-9, "70 degrees on 540");
        check(MilScale.pixelsPerMil(0.0, 540.0) == 0.0 && MilScale.pixelsPerMil(180.0, 540.0) == 0.0
            && MilScale.pixelsPerMil(70.0, 0.0) == 0.0 && MilScale.pixelsPerMil(Double.NaN, 540.0) == 0.0, "degenerate input gives zero");

        // Spacing: smallest option that keeps dots at least 5 px apart.
        check(MilScale.spacingMils(0.5) == 10, "0.5 px/mil needs 10 mil dots");
        check(MilScale.spacingMils(1.0) == 5, "1 px/mil allows 5 mil dots");
        check(MilScale.spacingMils(0.385) == 15, "default view uses 15 mil dots (15 x 0.385 = 5.8 px)");
        check(MilScale.spacingMils(0.19) == 30, "a very wide view uses 30 mil dots (30 x 0.19 = 5.7 px)");
        check(MilScale.spacingMils(0.0001) == 200, "the coarsest spacing is the fallback");
        for (double ppm : new double[] {0.1, 0.19, 0.385, 0.9, 2.0}) {
            int s = MilScale.spacingMils(ppm);
            check(s * ppm < 2.0 * MilScale.MIN_DOT_PIXELS || s == 5, "the disc stays compact: spacing " + s + " at " + ppm);
        }
        for (double ppm : new double[] {0.05, 0.2, 0.385, 1.0, 3.0}) {
            int spacing = MilScale.spacingMils(ppm);
            check(spacing * ppm >= MilScale.MIN_DOT_PIXELS || spacing == 200, "dots are never closer than the minimum at " + ppm);
        }

        int[] dots = MilScale.dotOffsets(20, 0.385);
        check(dots.length == MilScale.DOTS_PER_ARM, "five dots per arm");
        for (int i = 1; i < dots.length; i++) check(dots[i] > dots[i - 1], "dots move outward");
        check(dots[0] == 8 && dots[4] == 39, "offsets for 20 mil at 0.385 px/mil: " + dots[0] + ", " + dots[4]);
        int radius = MilScale.discRadius(20, 0.385);
        check(radius > dots[4] && radius <= dots[4] + 5, "the disc passes just beyond the last dot: " + radius);

        // Range readout.
        check(RangeReadout.format(347.4).equals("347") && RangeReadout.format(347.6).equals("348"), "rounded to whole blocks");
        check(RangeReadout.format(0.0).equals("0") && RangeReadout.format(600.0).equals("600"), "limits are shown");
        check(RangeReadout.format(2500.4).equals("2500"), "no maximum: far distances are shown");
        check(RangeReadout.format(Double.NaN).equals("----") && RangeReadout.format(-1.0).equals("----")
            && RangeReadout.format(Double.POSITIVE_INFINITY).equals("----"), "unknown is shown as ----");
        check(RangeReadout.known(12.0) && !RangeReadout.known(Double.NaN), "known flag");
        check(RangeReadout.RAYCAST_LIMIT >= 4096.0, "the raycast bound is a sanity bound, well past the old 600");
        System.out.println("Reticle and rangefinder: all self-tests passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
