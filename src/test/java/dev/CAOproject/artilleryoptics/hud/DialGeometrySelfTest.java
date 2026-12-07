// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class DialGeometrySelfTest {
    private DialGeometrySelfTest() {}

    public static void main(String[] args) {
        double radius = 112.0;
        double max = ElevationScale.MAX_DEGREES;
        int rows = 0;
        for (double dy = 0.0; dy <= radius; dy += 0.5) {
            double[] span = DialGeometry.rowSpan(dy, radius, max);
            if (span == null) {
                check(dy > radius * Math.sin(Math.toRadians(max)) - 1.0e-9, "a row inside the sector has a span (dy=" + dy + ")");
                continue;
            }
            rows++;
            check(span[0] <= span[1], "span is ordered");
            for (double dx : new double[] {span[0], (span[0] + span[1]) / 2.0, span[1]}) {
                if (dx == 0.0 && dy == 0.0) continue; // the origin itself has no angle
                double angle = dx == 0.0 ? 90.0 : Math.toDegrees(Math.atan2(dy, dx));
                check(angle <= max + 1.0e-6, "no filled pixel above 60 degrees: dy=" + dy + " dx=" + dx + " angle=" + angle);
                check(Math.hypot(dx, dy) <= radius + 1.0e-6, "no filled pixel beyond the radius");
            }
        }
        check(rows > 100, "the sector is actually filled");
        check(DialGeometry.rowSpan(radius * Math.sin(Math.toRadians(max)) + 1.0, radius, max) == null, "nothing above the 60 degree top");
        check(DialGeometry.rowSpan(-1.0, radius, max) == null && DialGeometry.rowSpan(radius + 1.0, radius, max) == null, "outside the rows");
        double[] base = DialGeometry.rowSpan(0.0, radius, max);
        check(base[0] == 0.0 && Math.abs(base[1] - radius) < 1.0e-9, "baseline row spans the whole radius");
        // A point at 59 degrees and 90% radius must be covered; one at 61 degrees must not.
        check(covered(0.9 * radius, 59.0, radius, max), "59 degrees is backed");
        check(!covered(0.9 * radius, 61.0, radius, max), "61 degrees is not backed");
        System.out.println("Dial geometry: all self-tests passed.");
    }

    private static boolean covered(double r, double deg, double radius, double max) {
        double dx = r * Math.cos(Math.toRadians(deg));
        double dy = r * Math.sin(Math.toRadians(deg));
        double[] span = DialGeometry.rowSpan(dy, radius, max);
        return span != null && dx >= span[0] - 1.0e-9 && dx <= span[1] + 1.0e-9;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
