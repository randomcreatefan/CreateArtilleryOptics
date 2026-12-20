// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.recon.ReconStore;

public final class MapSelfTest {
    private MapSelfTest() {}

    public static void main(String[] args) {
        testGridRef();
        testCertainty();
        testTiles();
        testViewMath();
        testZoomAndFit();
        testLayersAndPick();
        testTerrainPalette();
        testRotationReadout();
        testCannonSelection();
        System.out.println("Map core: all self-tests passed.");
    }

    private static void testGridRef() {
        check(GridRef.of(0, 0).equals("X0 Z0") && GridRef.of(99.9, 100).equals("X0 Z1"), "positive cells");
        check(GridRef.of(-0.1, -100).equals("XM1 ZM1"), "negative cells use M: " + GridRef.of(-0.1, -100));
        check(GridRef.of(-100.1, 250).equals("XM2 Z2"), "-100.1 is cell M2");
        check(GridRef.ofCell(-3, 4).equals("XM3 Z4"), "ofCell");
        check(GridRef.cellOf(-1) == -1 && GridRef.cellOf(100) == 1, "cellOf floors");
    }

    private static void testCertainty() {
        check(Certainty.ofObservation(Provenance.PROBE, 0) == Certainty.LIVE, "a fresh probe sphere is LIVE");
        check(Certainty.ofObservation(Provenance.PROBE, ReconStore.LIVE_TICKS) == Certainty.LIVE, "still LIVE at 30 s");
        check(Certainty.ofObservation(Provenance.PROBE, ReconStore.LIVE_TICKS + 1) == Certainty.STALE, "STALE after 30 s");
        check(Certainty.ofObservation(Provenance.SPOTTER, 5) == Certainty.CONFIRMED, "a fresh Spotter scan is CONFIRMED");
        check(Certainty.ofObservation(Provenance.SPOTTER, 100000) == Certainty.STALE, "and goes STALE");
        check(Certainty.ofObservation(Provenance.PROBE, -5) == Certainty.LIVE, "a clock skew does not make it stale");
    }

    private static void testTiles() {
        check(MapTiles.tileFor(0.25) == 1 && MapTiles.tileFor(1) == 1 && MapTiles.tileFor(2) == 4 && MapTiles.tileFor(4) == 4
            && MapTiles.tileFor(8) == 16 && MapTiles.tileFor(32) == 16, "tile size ladder");
        check(MapTiles.tilesPerSide(1) == 100 && MapTiles.tilesPerSide(4) == 25 && MapTiles.tilesPerSide(16) == 7, "tiles per side (100 is not a multiple of 16)");
        Map<Integer, Integer> columns = new HashMap<>();
        columns.put(0 * 100 + 0, 70 + 66);    // local (0,0)
        columns.put(1 * 100 + 1, 75 + 66);    // local (1,1), same 4-tile
        columns.put(3 * 100 + 3, 1);          // nothing exposed, same tile
        columns.put(10 * 100 + 10, 0);        // unknown, own tile
        columns.put(99 * 100 + 99, 80 + 66);  // last column
        int[] t4 = MapTiles.aggregate(columns, 4);
        check(t4[0] == 75 + 66, "a tile keeps the highest surface among its columns");
        check(t4[2 * 25 + 2] == 0, "an unknown-only tile stays unknown");
        check(t4[1] == MapTiles.ABSENT, "a tile with no columns is ABSENT, not flat");
        check(t4[24 * 25 + 24] == 80 + 66, "the last tile holds the last column");
        int[] t16 = MapTiles.aggregate(columns, 16);
        check(t16[0] == 75 + 66 && t16[6 * 7 + 6] == 80 + 66, "coarse tiles, including the partial edge tile");
        Map<Integer, Integer> mixed = new HashMap<>();
        mixed.put(0, 1);
        mixed.put(1, 66 + 10);
        check(MapTiles.aggregate(mixed, 4)[0] == 66 + 10, "a surface beats nothing-exposed in a tile");
    }

    private static MapView view() {
        MapView v = new MapView();
        v.setViewport(400, 300);
        v.setCenter(1000, -500);
        return v;
    }

    private static void testViewMath() {
        MapView v = view();
        check(v.blocksPerPixel() == 4.0, "default zoom is 4 blocks per pixel");
        check(near(v.toScreenX(1000), 200) && near(v.toScreenY(-500), 150), "the centre is the middle of the viewport");
        check(v.toScreenY(-600) < v.toScreenY(-500), "north (smaller z) is toward the top");
        check(v.toScreenX(1100) > v.toScreenX(1000), "east is to the right");
        for (double x : new double[] {-3000, 0, 1234.5}) check(near(v.toWorldX(v.toScreenX(x)), x), "x round trip " + x);
        for (double z : new double[] {-3000, 0, 987.6}) check(near(v.toWorldZ(v.toScreenY(z)), z), "z round trip " + z);
        v.pan(10, -20);
        check(near(v.centerX(), 1000 - 40) && near(v.centerZ(), -500 + 80), "dragging right moves the centre west so content follows the cursor");
    }

    private static void testZoomAndFit() {
        MapView v = view();
        double wx = v.toWorldX(100);
        double wz = v.toWorldZ(50);
        check(v.zoomAt(100, 50, 1) && v.blocksPerPixel() == 2.0, "zoom in one step");
        check(near(v.toWorldX(100), wx) && near(v.toWorldZ(50), wz), "the point under the cursor stays put");
        for (int i = 0; i < 10; i++) v.zoomAt(100, 50, 1);
        check(v.blocksPerPixel() == 0.25 && !v.zoomAt(100, 50, 1), "zoom stops at the closest level");
        for (int i = 0; i < 12; i++) v.zoomAt(300, 200, -1);
        check(v.blocksPerPixel() == 32.0 && !v.zoomAt(300, 200, -1), "and at the widest");

        v.fit(0, 0, 400, 200, 20);
        check(near(v.centerX(), 200) && near(v.centerZ(), 100), "fit centres on the bounds");
        check(400 / v.blocksPerPixel() <= 360 && 200 / v.blocksPerPixel() <= 260, "everything is inside the margins");
        check(v.zoomIndex() == 0 || 400 / BLOCKS(v.zoomIndex() - 1) > 360 || 200 / BLOCKS(v.zoomIndex() - 1) > 260, "and it is the closest zoom that fits");
        v.fit(5, 5, 5, 5, 20);
        check(v.zoomIndex() == 0, "a single point zooms all the way in");
    }

    private static double BLOCKS(int i) { return MapView.BLOCKS_PER_PIXEL[i]; }

    private static void testLayersAndPick() {
        MapView v = view();
        for (MapView.Layer layer : MapView.Layer.values()) {
            check(v.layerOn(layer) == (layer != MapView.Layer.DEPLOYMENTS), layer + " default: every layer on except the Spotter deployments");
        }
        check(v.toggle(MapView.Layer.DEPLOYMENTS) && v.layerOn(MapView.Layer.DEPLOYMENTS), "deployments can be turned on");
        check(!v.toggle(MapView.Layer.DEPLOYMENTS) && !v.layerOn(MapView.Layer.DEPLOYMENTS), "and back off");
        check(!v.toggle(MapView.Layer.RANGES) && !v.layerOn(MapView.Layer.RANGES) && v.layerOn(MapView.Layer.CANNONS), "layers toggle independently");
        check(v.toggle(MapView.Layer.RANGES) && v.layerOn(MapView.Layer.RANGES), "and back on");
        check(v.selected() == -1, "nothing selected");
        v.select(2);
        check(v.selected() == 2, "selection");
        List<double[]> points = List.of(new double[] {10, 10}, new double[] {50, 50}, new double[] {52, 49});
        check(MapView.nearest(points, 51, 50, 8) == 2 || MapView.nearest(points, 51, 50, 8) == 1, "the nearest within reach");
        check(MapView.nearest(points, 52, 49, 8) == 2, "exact hit");
        check(MapView.nearest(points, 200, 200, 8) == -1, "nothing within reach");
        check(MapView.nearest(List.of(), 1, 1, 8) == -1, "empty list");
    }

    private static int dist(int a, int b) {
        return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
    }

    private static void testTerrainPalette() {
        int n = TerrainPalette.steps();
        for (int i = 0; i < n; i++) {
            check((TerrainPalette.stepColor(i) >>> 24) == 0xFF, "palette step " + i + " is opaque");
            if (i > 0) check(dist(TerrainPalette.stepColor(i), TerrainPalette.stepColor(i - 1)) >= 45, "adjacent palette steps " + i + " are clearly different colours");
        }
        check(TerrainPalette.color(-1000) == TerrainPalette.stepColor(0), "clamped below");
        check(TerrainPalette.color(1000) == TerrainPalette.stepColor(n - 1), "clamped above");
        check(TerrainPalette.color(-TerrainPalette.RANGE) == TerrainPalette.stepColor(0), "bottom of the range is the first colour");
        int changes = 0;
        for (int y = -TerrainPalette.RANGE; y < TerrainPalette.RANGE; y++) {
            if (TerrainPalette.color(y) != TerrainPalette.color(y + 1)) changes++;
        }
        check(changes == n - 1, "every step colour is reachable exactly once going up");
        for (int y = -TerrainPalette.RANGE; y <= TerrainPalette.RANGE; y++) {
            int c = TerrainPalette.color(y);
            boolean blueDominant = (c & 0xFF) > ((c >> 16) & 0xFF) + 25 && (c & 0xFF) >= ((c >> 8) & 0xFF);
            if (y > -TerrainPalette.RANGE / 2) check(!blueDominant, "no blue-dominant colour above the lowest quarter, y=" + y);
        }
        int base = TerrainPalette.color(0);
        check(TerrainPalette.relief(base, 0) == base, "flat ground is unchanged");
        check(TerrainPalette.relief(base, 5) != base && TerrainPalette.relief(base, -5) != base, "slopes change the colour");
        check(TerrainPalette.relief(0xFFFFFFFF, 100) == 0xFFFFFFFF, "relief never overflows white");
        check((TerrainPalette.relief(base, -100) >>> 24) == 0xFF, "relief stays opaque");
    }

    private static void testRotationReadout() {
        check(RotationReadout.remaining(3.0, -7.5) == 7.5, "remaining is the larger angle");
        check(RotationReadout.remaining(-9.0, 2.0) == 9.0, "remaining ignores the sign");
        check(RotationReadout.remaining(Double.NaN, -4.0) == 4.0 && RotationReadout.remaining(5.0, Double.NaN) == 5.0, "one unknown angle");
        check(Double.isNaN(RotationReadout.remaining(Double.NaN, Double.NaN)), "both unknown");
        check(RotationReadout.label(RotationReadout.TURNING, 12.34, false).equals("TURN 12.3"), "turning label");
        check(RotationReadout.label(RotationReadout.TURNING, Double.NaN, false).equals("TURN --"), "turning label before the first tick");
        check(RotationReadout.label(RotationReadout.TURNING, 1.0, true).equals("TURN 1.0 > FIRE"), "fire on arrival is shown");
        check(RotationReadout.label(RotationReadout.WAITING_POWER, 5.0, false).equals("NO POWER"), "no power label");
        check(RotationReadout.label(RotationReadout.HELD, 5.0, true).equals("HELD > FIRE"), "held label");
        check(RotationReadout.stateText(RotationReadout.WAITING_POWER).contains("POWER") && RotationReadout.stateText(RotationReadout.TURNING).equals("TURNING"), "state text");
        check(RotationReadout.signed(2.04).equals("+2.0") && RotationReadout.signed(-0.5).equals("-0.5") && RotationReadout.signed(Double.NaN).equals("--"), "signed angles");
    }

    private static void testCannonSelection() {
        CannonSelection s = new CannonSelection();
        check(s.isEmpty() && s.primary() == null && s.size() == 0, "starts empty");
        s.clickCannon("a", false);
        check(s.size() == 1 && "a".equals(s.primary()) && s.contains("a"), "a plain click selects one");
        s.clickCannon("b", false);
        check(s.size() == 1 && !s.contains("a") && "b".equals(s.primary()), "a plain click on another replaces the selection");
        s.clickCannon("a", true);
        s.clickCannon("c", true);
        check(s.size() == 3 && "c".equals(s.primary()) && s.keys().equals(java.util.List.of("b", "a", "c")), "additive clicks add, in order");
        s.clickCannon("c", true);
        check(s.size() == 2 && !s.contains("c") && "a".equals(s.primary()), "additive click on a selected cannon removes it, and the primary moves back");
        s.clickCannon("b", true);
        check(s.size() == 1 && "a".equals(s.primary()), "removing a non-primary keeps the primary");
        s.clickEmpty(true);
        check(s.size() == 1, "an additive click on empty map keeps the selection");
        s.clickEmpty(false);
        check(s.isEmpty() && s.primary() == null, "a plain click on empty map clears");
        s.selectAll(java.util.List.of("x", "y", "z"));
        check(s.size() == 3 && "z".equals(s.primary()), "select all");
        s.retain(java.util.List.of("y", "q"));
        check(s.size() == 1 && s.contains("y") && "y".equals(s.primary()), "a refresh drops cannons that are gone and re-picks the primary");
        s.retain(java.util.List.of());
        check(s.isEmpty() && s.primary() == null, "all gone");
        s.selectAll(java.util.List.of());
        check(s.isEmpty() && s.primary() == null, "select all of nothing");
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1.0e-9; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
