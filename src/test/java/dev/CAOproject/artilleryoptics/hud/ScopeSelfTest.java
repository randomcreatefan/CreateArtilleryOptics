// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class ScopeSelfTest {
    private ScopeSelfTest() {}

    public static void main(String[] args) {
        testMask();
        testDots();
        testClearRight();
        System.out.println("Scope: all self-tests passed.");
    }

    private static void testMask() {
        int width = 200;
        int height = 120;
        double cx = width / 2.0;
        double cy = height / 2.0;
        double radius = ScopeMask.radiusFor(height);
        check(Math.abs(radius - 40.8) < 1.0e-9, "radius is 34% of the height");
        int holes = 0;
        for (int row = 0; row < height; row++) {
            int[] hole = ScopeMask.hole(row, cx, cy, radius, width);
            for (int x = 0; x < width; x++) {
                double dx = x + 0.5 - cx;
                double dy = row + 0.5 - cy;
                boolean inside = dx * dx + dy * dy <= radius * radius;
                boolean marked = hole != null && x >= hole[0] && x < hole[1];
                check(inside == marked, "pixel " + x + "," + row + " inside=" + inside + " marked=" + marked);
                if (marked) holes++;
            }
        }
        check(holes > 4000 && holes < 5500, "the hole has the area of a circle of radius 40.8: " + holes);
        check(ScopeMask.hole(0, cx, cy, radius, width) == null && ScopeMask.hole(height - 1, cx, cy, radius, width) == null,
            "the top and bottom rows are fully black");
        int[] middle = ScopeMask.hole(height / 2, cx, cy, radius, width);
        check(middle != null && middle[0] > 0 && middle[1] < width, "the middle row has a hole in the middle");
        // A circle larger than the screen is clamped, never negative or past the width.
        int[] clamped = ScopeMask.hole(60, cx, cy, 1000.0, width);
        check(clamped[0] == 0 && clamped[1] == width, "a huge circle covers the row");
        check(ScopeMask.hole(60, cx, cy, 0.2, width) == null, "a circle smaller than a pixel shows nothing");
    }

    private static void testDots() {
        check(MilScale.spacingMils(0.378, 24.0) == 75, "wide field of view at full resolution uses 75 mil dots");
        check(MilScale.spacingMils(1.0, 24.0) == 25, "1 px/mil needs 25 mil dots for 24 px");
        check(MilScale.spacingMils(0.0001, 24.0) == 200, "fallback to the coarsest");
        int[] dots = MilScale.dotOffsets(75, 0.378, 367.0 - 24.0);
        check(dots.length == 12, "twelve dots fit inside the scope: " + dots.length);
        for (int i = 1; i < dots.length; i++) check(dots[i] > dots[i - 1], "ascending");
        check(dots[dots.length - 1] <= 367 - 24 + 1, "none beyond the limit");
        check(MilScale.dotOffsets(10, 0.0, 100.0).length == 0 && MilScale.dotOffsets(10, 1.0, 5.0).length == 0, "degenerate input");
        check(MilScale.dotOffsets(10, 1.0, 100.0).length == 10 && MilScale.dotOffsets(10, 1.0, 100.0)[9] == 100, "exactly at the limit counts");
    }

    private static void testClearRight() {
        double cx = 240;
        double cy = 135;
        double r = 100;
        check(ScopeMask.clearRight(cx, cy, r, 0, 30) == Double.POSITIVE_INFINITY, "rows above the circle are unlimited");
        check(ScopeMask.clearRight(cx, cy, r, 240, 270) == Double.POSITIVE_INFINITY, "rows below the circle are unlimited");
        check(Math.abs(ScopeMask.clearRight(cx, cy, r, 100, 170) - (cx - r)) < 1.0e-9, "rows through the centre stop at the circle's left edge");
        check(Math.abs(ScopeMask.clearRight(cx, cy, r, 40, 95) - (cx - Math.sqrt(r * r - 40.0 * 40.0))) < 1.0e-9, "rows above the centre use the row nearest it");
        // Brute force: nothing left of the result touches the circle in any row of the range.
        double[][] ranges = {{30, 121}, {36, 60}, {20, 135}, {150, 230}, {80, 100}};
        for (double[] range : ranges) {
            double limit = ScopeMask.clearRight(cx, cy, r, range[0], range[1]);
            for (double y = range[0]; y <= range[1]; y += 0.25) {
                for (double x = 0; x < Math.min(limit, 480); x += 0.5) {
                    double dx = x - cx;
                    double dy = y - cy;
                    check(dx * dx + dy * dy >= r * r - 1.0e-6, "point " + x + "," + y + " left of " + limit + " is inside the circle");
                }
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
