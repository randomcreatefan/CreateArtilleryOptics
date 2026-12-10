// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.List;

public final class RadarSelfTest {
    private RadarSelfTest() {}

    public static void main(String[] args) {
        testCodec();
        testProjection();
        testFitRadius();
        testShade();
        testTerrainMapGridOverload();
        testIntelColumns();
        testIntelSelection();
        System.out.println("Radar core: all self-tests passed.");
    }

    private static void testCodec() {
        check(GridCodec.decode(GridCodec.encode(ColumnGrid.UNKNOWN)) == ColumnGrid.UNKNOWN, "UNKNOWN survives");
        check(GridCodec.decode(GridCodec.encode(ColumnGrid.NONE)) == ColumnGrid.NONE, "NONE survives");
        check(GridCodec.encode(ColumnGrid.UNKNOWN) == 0 && GridCodec.encode(ColumnGrid.NONE) == 1, "sentinels are one byte as varints");
        for (int y = -64; y <= 320; y++) {
            int wire = GridCodec.encode(y);
            check(wire >= 2, "a surface never collides with a sentinel at y=" + y);
            check(GridCodec.decode(wire) == y, "round trip at y=" + y);
        }
    }

    private static void testProjection() {
        RadarProjection p = new RadarProjection(100.0, -50.0, 300.0, 120);
        check(Math.abs(p.blocksPerPixel() - 5.0) < 1.0e-9, "120 px over 600 blocks is 5 blocks per pixel");
        check(Math.abs(p.pixelX(100.0) - 60.0) < 1.0e-9 && Math.abs(p.pixelY(-50.0) - 60.0) < 1.0e-9, "the centre is the middle");
        check(p.pixelY(-150.0) < p.pixelY(-50.0), "north (smaller z) is toward the top");
        check(p.pixelX(200.0) > p.pixelX(100.0), "east (larger x) is to the right");
        for (int px = 0; px < 120; px += 7) {
            check((int) Math.floor(p.pixelX(p.worldX(px))) == px, "pixel x round trip " + px);
            check((int) Math.floor(p.pixelY(p.worldZ(px))) == px, "pixel y round trip " + px);
        }
        check(p.inside(0, 0) && p.inside(119.9, 119.9) && !p.inside(-0.1, 5) && !p.inside(120.0, 5), "inside test");
        check(Math.abs(p.worldX(0) - (100.0 - 300.0 + 2.5)) < 1.0e-9, "first pixel centre");
    }

    private static void testFitRadius() {
        check(RadarProjection.fitRadius(0.0) == 150.0 && RadarProjection.fitRadius(Double.NaN) == 150.0, "minimum radius");
        check(RadarProjection.fitRadius(151.0) == 200.0, "rounded up to the next 50");
        check(RadarProjection.fitRadius(200.0) == 200.0, "exact multiple stays");
        check(RadarProjection.fitRadius(509.4) == 550.0, "a Heaven's Fury salvo landing at 509");
        check(RadarProjection.fitRadius(5000.0) == 600.0, "capped at 600");
    }

    private static void testShade() {
        check(HeightShade.brightness(HeightShade.color(-100)) == HeightShade.brightness(HeightShade.color(-64)), "clamped below");
        check(HeightShade.brightness(HeightShade.color(100)) == HeightShade.brightness(HeightShade.color(64)), "clamped above");
        int last = -1;
        for (double rel = -64; rel <= 64; rel += 8) {
            int b = HeightShade.brightness(HeightShade.color(rel));
            check(b > last, "higher is lighter at " + rel);
            last = b;
        }
        check((HeightShade.color(0) >>> 24) == 0xFF, "opaque");
    }

    private static void testTerrainMapGridOverload() {
        ColumnGrid grid = new ColumnGrid(10, 20, 2, 2, new int[] {5, ColumnGrid.NONE, ColumnGrid.UNKNOWN, 9});
        TerrainMap map = new TerrainMap();
        map.add(grid, 77);
        check(map.column(10, 20).state() == TerrainMap.State.SURFACE && map.column(10, 20).topY() == 5, "surface");
        check(map.column(10, 21).state() == TerrainMap.State.NO_SURFACE, "nothing exposed");
        check(map.column(11, 20).state() == TerrainMap.State.UNKNOWN, "unknown");
        check(map.column(11, 21).topY() == 9 && map.column(11, 21).observedTick() == 77, "tick is kept");
        check(map.column(0, 0).state() == TerrainMap.State.UNAVAILABLE, "outside is unavailable");
        SphereScan scan = new SphereScan(List.of(), Double.NaN, Double.NaN, Double.NaN, Double.NaN, 0, 0, 0, 4, grid);
        TerrainMap viaObservation = new TerrainMap();
        viaObservation.add(new SphereObservation("A", 1, 1, new dev.CAOproject.artilleryoptics.sim.Vec3d(0, 0, 0), 10.0, 77, scan));
        check(viaObservation.column(11, 21).topY() == 9 && viaObservation.column(11, 21).observedTick() == 77, "same result through an observation");
    }

    private static void testIntelColumns() {
        TerrainMap map = new TerrainMap();
        map.addColumn(5, 7, 70, 100L);
        check(map.column(5, 7).state() == TerrainMap.State.SURFACE && map.column(5, 7).topY() == 70, "a column is added as a surface");
        map.addColumn(5, 7, 72, 50L);
        check(map.column(5, 7).topY() == 70, "an older surface does not replace a newer one");
        map.addColumn(5, 7, 74, 150L);
        check(map.column(5, 7).topY() == 74, "a newer surface replaces an older one");
        map.addColumn(6, 7, ColumnGrid.NONE, 10L);
        map.addColumn(7, 7, ColumnGrid.UNKNOWN, 10L);
        check(map.column(6, 7).state() == TerrainMap.State.NO_SURFACE && map.column(7, 7).state() == TerrainMap.State.UNKNOWN, "sentinels survive");
        check(map.column(99, 99).state() == TerrainMap.State.UNAVAILABLE, "an unobserved column stays unavailable");
        TerrainMap probes = new TerrainMap();
        probes.addColumn(1, 1, 60, 500L);
        TerrainMap intel = new TerrainMap();
        intel.addColumn(1, 1, 65, 400L);
        intel.addColumn(2, 2, 66, 400L);
        check(TerrainMap.best(probes.column(1, 1), intel.column(1, 1)).topY() == 60, "the newer observation wins between two maps");
        check(TerrainMap.best(probes.column(2, 2), intel.column(2, 2)).topY() == 66, "intel fills a column the probes never saw");
        check(TerrainMap.best(probes.column(3, 3), intel.column(3, 3)).state() == TerrainMap.State.UNAVAILABLE, "nothing anywhere stays unavailable, never flat");
    }

    private static void testIntelSelection() {
        var cells = java.util.List.of(new IntelSelection.Candidate(0, 0, 100), new IntelSelection.Candidate(1, 0, 100),
            new IntelSelection.Candidate(5, 5, 100), new IntelSelection.Candidate(-1, 0, 0), new IntelSelection.Candidate(2, 0, 100));
        check(Math.abs(IntelSelection.distanceTo(cells.get(0), 50, 50)) < 1.0e-9, "inside a cell is distance 0");
        check(Math.abs(IntelSelection.distanceTo(cells.get(1), 50, 50) - 50.0) < 1.0e-9, "the next cell over is 50 blocks away");
        var all = IntelSelection.select(cells, 50, 50, 600, 10_000, 100);
        check(all.equals(java.util.List.of(0, 1, 4)), "within reach, nearest first, empty cells and far cells left out: " + all);
        check(IntelSelection.select(cells, 50, 50, 600, 250, 100).equals(java.util.List.of(0, 1)), "the column budget ends the selection");
        check(IntelSelection.select(cells, 50, 50, 600, 10_000, 1).equals(java.util.List.of(0)), "the cell limit ends the selection");
        check(IntelSelection.select(cells, 50, 50, 600, 50, 100).isEmpty(), "a cell that does not fit ends it, nothing scattered");
        check(IntelSelection.select(cells, 50, 50, 20, 10_000, 100).equals(java.util.List.of(0)), "radius limits what is in reach");
        check(IntelSelection.select(java.util.List.of(), 0, 0, 600, 10, 10).isEmpty(), "nothing in, nothing out");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
