// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import dev.CAOproject.artilleryoptics.history.HistoryObservation;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.solution.TerrainHeights;

public final class TargetDesignationSelfTest {
    private TargetDesignationSelfTest() {}

    public static void main(String[] args) {
        TerrainHeights flat70 = (x, z) -> (x >= 100 && x < 110 && z >= 200 && z < 210) ? 71.0 : Double.NaN;

        TargetDesignation.Parsed p = TargetDesignation.parse("120, -45");
        check(p.valid() && p.x() == 120 && p.z() == -45 && !p.hasManualY(), "x z parses");
        p = TargetDesignation.parse("12.9 80 -0.5");
        check(p.valid() && p.x() == 12 && p.z() == -1 && p.manualY() == 80.0, "x y z parses, blocks floor");
        for (String bad : new String[] {"", "  ", "1", "1 2 3 4", "a b", "1 NaN", "1e99 2"}) {
            check(!TargetDesignation.parse(bad).valid(), "rejects '" + bad + "'");
        }

        TargetDesignation.Designated d = TargetDesignation.fromText("105 999 205", flat70);
        check(d.ok() && d.y() == 71.0 && d.source() == TargetDesignation.HeightSource.PROBED_SURFACE, "known surface wins over a typed Y");
        d = TargetDesignation.fromText("500 500", flat70);
        check(d.status() == TargetDesignation.Status.UNKNOWN_SURFACE && Double.isNaN(d.y()), "unobserved column cannot be designated");
        d = TargetDesignation.fromText("500 88 500", flat70);
        check(d.ok() && d.y() == 88.0 && d.source() == TargetDesignation.HeightSource.MANUAL && d.message().contains("MANUAL"), "manual height is labelled");
        d = TargetDesignation.fromMapClick(105.7, 205.2, flat70);
        check(d.ok() && d.x() == 105 && d.z() == 205 && d.y() == 71.0, "map click uses the block under the cursor");
        check(TargetDesignation.fromMapClick(Double.NaN, 1, flat70).status() == TargetDesignation.Status.BAD_INPUT, "bad click");
        check(TargetDesignation.fromText("x y", flat70).status() == TargetDesignation.Status.BAD_INPUT, "bad text");

        // History adapter: surfaces answer with top face; NONE, missing columns and missing cells are unknown.
        IntelligenceHistory history = new IntelligenceHistory();
        int[] top = new int[4];
        top[0] = 64;                  // (10, 20)
        top[1] = ColumnGrid.NONE;     // (10, 21)
        top[2] = ColumnGrid.UNKNOWN;  // (11, 20)
        top[3] = -12;                 // (11, 21), below zero
        history.record(new HistoryObservation(new ColumnGrid(10, 20, 2, 2, top), 100L, Provenance.PROBE, "test"));
        TerrainHeights h = new HistoryTerrainHeights(history);
        check(h.topFace(10, 20) == 65.0, "surface is block Y + 1");
        check(Double.isNaN(h.topFace(10, 21)), "nothing exposed is not a surface");
        check(Double.isNaN(h.topFace(11, 20)), "unknown column");
        check(h.topFace(11, 21) == -11.0, "negative surface");
        check(Double.isNaN(h.topFace(5000, 5000)), "missing cell");
        check(Double.isNaN(h.topFace(-3, -3)), "missing column in another cell");
        check(TargetDesignation.fromText("10 20", h).y() == 65.0, "designate from history");
        System.out.println("Target designation: all self-tests passed.");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
