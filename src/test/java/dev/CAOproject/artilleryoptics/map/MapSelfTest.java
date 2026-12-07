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
        for (MapView.Layer layer : MapView.Layer.values()) check(v.layerOn(layer), layer + " starts on");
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

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1.0e-9; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
