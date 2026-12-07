// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

public final class SliceSelfTest {
    private SliceSelfTest() {}

    public static void main(String[] args) {
        testGeometry();
        testWindow();
        testModel();
        System.out.println("Slice core: all self-tests passed.");
    }

    private static void testGeometry() {
        SliceGeometry.Line north = SliceGeometry.line(100, 200, 0.0, 0.0, 50.0);
        check(close(north.x1(), 100) && close(north.z1(), 150), "bearing 0 runs toward -Z (north)");
        SliceGeometry.Line east = SliceGeometry.line(100, 200, 90.0, 0.0, 50.0);
        check(close(east.x1(), 150) && close(east.z1(), 200), "bearing 90 runs toward +X (east)");
        SliceGeometry.Line south = SliceGeometry.line(0, 0, 180.0, 0.0, 10.0);
        check(close(south.x1(), 0) && close(south.z1(), 10), "bearing 180 runs toward +Z (south)");
        SliceGeometry.Line shifted = SliceGeometry.line(100, 200, 0.0, 5.0, 50.0);
        check(close(shifted.x0(), 105) && close(shifted.z0(), 200), "right of a northward bore is east");
        SliceGeometry.Line facingEast = SliceGeometry.line(0, 0, 90.0, 4.0, 1.0);
        check(close(facingEast.x0(), 0) && close(facingEast.z0(), 4), "right of an eastward bore is south (+Z)");
        for (double bearing : new double[] {0, 33.3, 90, 135, 200, 271, 359}) {
            for (double lateral : new double[] {-12, 0, 7.5}) {
                SliceGeometry.Line l = SliceGeometry.line(-40, 17, bearing, lateral, 123.0);
                check(close(SliceGeometry.lateralOf(-40, 17, bearing, l.x0(), l.z0()), lateral), "lateral round trip " + bearing);
                check(close(SliceGeometry.alongOf(-40, 17, bearing, l.x1(), l.z1()), 123.0), "along round trip " + bearing);
                check(close(SliceGeometry.alongOf(-40, 17, bearing, l.x0(), l.z0()), 0.0), "the slice starts level with the cannon");
            }
        }
        check(close(SliceGeometry.bearingOf(0, -1), 0) && close(SliceGeometry.bearingOf(1, 0), 90)
            && close(SliceGeometry.bearingOf(0, 1), 180) && close(SliceGeometry.bearingOf(-1, 0), 270), "bearing of the four headings");
        for (double bearing : new double[] {0, 12.5, 90, 181, 359}) {
            SliceGeometry.Line l = SliceGeometry.line(0, 0, bearing, 0, 1.0);
            check(Math.abs(SliceGeometry.bearingOf(l.x1() - l.x0(), l.z1() - l.z0()) - bearing) < 1.0e-7, "bearing round trip " + bearing);
        }
        check(close(Math.hypot(north.x1() - north.x0(), north.z1() - north.z0()), 50.0), "length is the requested length");
    }

    private static void testWindow() {
        double[] w = SliceGeometry.verticalWindow(-30, 25, 32);
        check(w[0] < -30 && w[1] > 25, "padded");
        double[] flat = SliceGeometry.verticalWindow(-2, 3, 32);
        check(flat[1] - flat[0] >= 32 - 1.0e-9, "a flat field keeps the minimum span");
        check(flat[0] <= -2 && flat[1] >= 3, "and still contains the data");
        double[] high = SliceGeometry.verticalWindow(40, 60, 32);
        check(high[0] < 0 && high[1] > 60, "the cannon's own height is always inside the window");
        double[] low = SliceGeometry.verticalWindow(-80, -50, 32);
        check(low[1] > 0 && low[0] < -80, "also when everything is below it");
    }

    private static void testModel() {
        SliceModel m = new SliceModel();
        m.sync(1, 2.5, 6.0);
        check(m.offset() == 0 && close(m.lateral(), 2.5), "starts on the centremost probe");
        check(m.scroll(3) && m.offset() == 3 && close(m.lateral(), 5.5), "scroll right");
        check(m.scroll(-5) && m.offset() == -2 && close(m.lateral(), 0.5), "scroll left past the centre");
        check(m.scroll(-100) && m.offset() == -6, "stops at the left end");
        check(!m.scroll(-1) && m.offset() == -6, "no wrap, no movement at the end");
        check(m.scroll(100) && m.offset() == 6 && !m.scroll(1), "stops at the right end");
        m.sync(1, 2.5, 6.0);
        check(m.offset() == 6, "the same salvo keeps the position");
        m.sync(1, 2.5, 3.0);
        check(m.offset() == 3, "a shrinking reach pulls the slice back inside");
        m.sync(2, -1.0, 6.0);
        check(m.offset() == 0 && close(m.lateral(), -1.0), "a new salvo recentres on its centremost probe");
        m.sync(2, 0.0, 0.0);
        check(!m.scroll(1) && !m.scroll(-1), "no reach means nowhere to go");
        m.reset();
        m.sync(2, 0.0, 5.0);
        check(m.offset() == 0, "reset");
    }

    private static boolean close(double a, double b) { return Math.abs(a - b) < 1.0e-9; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
