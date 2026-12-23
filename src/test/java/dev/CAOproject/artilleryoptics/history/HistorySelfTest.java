// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history;

import java.util.List;

import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.recon.GridCodec;

public final class HistorySelfTest {
    private HistorySelfTest() {}

    private static final int U = ColumnGrid.UNKNOWN;
    private static final int N = ColumnGrid.NONE;

    private static HistoryObservation obs(int originX, int originZ, int sizeX, int sizeZ, int[] top, long tick, Provenance p) {
        return new HistoryObservation(new ColumnGrid(originX, originZ, sizeX, sizeZ, top), tick, p, "test " + tick);
    }

    private static HistoryObservation one(int x, int z, int value, long tick, Provenance p) {
        return obs(x, z, 1, 1, new int[] {value}, tick, p);
    }

    public static void main(String[] args) {
        testNewCellAndCorroboration();
        testMergeRules();
        testChangeAndDiscrepancy();
        testReverseDiffsAndCompare();
        testRetention();
        testCellBoundaries();
        testSiteSurveyAmends();
        System.out.println("Intelligence history: all self-tests passed.");
    }

    private static void testNewCellAndCorroboration() {
        IntelligenceHistory h = new IntelligenceHistory();
        check(h.record(one(5, 5, U, 10, Provenance.PROBE)).get(0).kind() == IntelligenceHistory.Kind.NOTHING, "an all-unknown observation creates no cell");
        check(h.cells().isEmpty(), "and stores nothing");
        IntelligenceHistory.Update first = h.record(one(5, 5, 70, 20, Provenance.PROBE)).get(0);
        check(first.kind() == IntelligenceHistory.Kind.NEW_CELL && first.version() == 1, "a known column creates version 1");
        IntelligenceHistory.Update again = h.record(one(5, 5, 70, 30, Provenance.SPOTTER)).get(0);
        check(again.kind() == IntelligenceHistory.Kind.CORROBORATED && again.version() == 1, "an agreeing observation corroborates, no new version");
        HistoryCell cell = h.cell(0, 0);
        check(cell.versions().size() == 1 && cell.latestVersion().corroborations() == 1 && cell.latestVersion().lastConfirmedTick() == 30, "counter and timestamp updated");
        check(cell.latestVersion().provenance() == Provenance.PROBE, "the original provenance is kept");
        check(h.record(one(5, 5, U, 40, Provenance.PROBE)).get(0).kind() == IntelligenceHistory.Kind.NOTHING, "unknown over known does nothing");
    }

    private static void testMergeRules() {
        IntelligenceHistory h = new IntelligenceHistory();
        h.record(one(1, 1, 70, 1, Provenance.PROBE));
        h.record(one(1, 1, N, 2, Provenance.PROBE));
        check(h.cell(0, 0).latest().get(IntelligenceHistory.localIndex(1, 1)) == 70 + 66, "nothing-exposed never replaces a known surface");
        check(h.cell(0, 0).versions().size() == 1, "and makes no version");
        h.record(one(2, 2, N, 3, Provenance.PROBE));
        IntelligenceHistory.Update refined = h.record(one(2, 2, 64, 4, Provenance.PROBE)).get(0);
        check(refined.kind() == IntelligenceHistory.Kind.NEW_VERSION && refined.refined() == 1 && refined.changed() == 0 && !refined.discrepancy(),
            "finding a surface where only emptiness was known refines the cell");
        IntelligenceHistory.Update fill = h.record(one(3, 3, 80, 5, Provenance.PROBE)).get(0);
        check(fill.refined() == 1, "a new column is a refinement");
    }

    private static void testChangeAndDiscrepancy() {
        IntelligenceHistory h = new IntelligenceHistory();
        h.record(one(10, 10, 70, 100, Provenance.PROBE));
        IntelligenceHistory.Update same = h.record(one(10, 10, 66, 200, Provenance.PROBE)).get(0);
        check(same.kind() == IntelligenceHistory.Kind.NEW_VERSION && same.changed() == 1 && !same.discrepancy(), "same provenance: changed since, not a discrepancy");
        IntelligenceHistory.Update other = h.record(one(10, 10, 72, 300, Provenance.SPOTTER)).get(0);
        check(other.changed() == 1 && other.discrepancy(), "changed data from a different provenance is flagged");
        HistoryCell cell = h.cell(0, 0);
        check(cell.versions().size() == 3 && cell.latestVersion().number() == 3, "three versions");
        check(cell.latestVersion().provenance() == Provenance.SPOTTER && cell.versions().get(0).provenance() == Provenance.PROBE, "every version keeps its provenance");
        check(h.record(one(10, 10, 72, 400, Provenance.PROBE)).get(0).kind() == IntelligenceHistory.Kind.CORROBORATED, "agreeing with the latest is corroboration even from another source");
    }

    private static void testReverseDiffsAndCompare() {
        IntelligenceHistory h = new IntelligenceHistory();
        // 2 x 2 area: values after each observation.
        h.record(obs(0, 0, 2, 2, new int[] {70, 71, N, U}, 10, Provenance.PROBE));       // v1: (0,0)=70 (0,1)=71 (1,0)=none
        h.record(obs(0, 0, 2, 2, new int[] {60, 71, 64, 90}, 20, Provenance.PROBE));     // v2: (0,0) changed to 60, (1,0) refined to 64, (1,1) refined to 90
        h.record(obs(0, 0, 2, 2, new int[] {60, 55, 64, 90}, 30, Provenance.PROBE));     // v3: (0,1) changed to 55
        HistoryCell cell = h.cell(0, 0);
        var v1 = cell.reconstruct(1);
        var v2 = cell.reconstruct(2);
        check(v1.get(IntelligenceHistory.localIndex(0, 0)) == 70 + 66 && v1.get(IntelligenceHistory.localIndex(0, 1)) == 71 + 66, "version 1 is recovered exactly");
        check(v1.get(IntelligenceHistory.localIndex(1, 0)) == 1 && !v1.containsKey(IntelligenceHistory.localIndex(1, 1)), "including what was then nothing-exposed and unobserved");
        check(v2.get(IntelligenceHistory.localIndex(0, 1)) == 71 + 66 && v2.get(IntelligenceHistory.localIndex(0, 0)) == 60 + 66, "version 2 is recovered exactly");
        check(cell.reconstruct(3).equals(cell.latest()), "the latest version is the full map");
        check(cell.reconstruct(9) == null, "a version that never existed is not invented");

        Comparison c31 = h.compare(0, 0, 3, 1);
        check(c31.changed() == 2 && c31.refined() == 2 && c31.unchanged() == 0, "v3 against v1: two surfaces changed, two columns refined");
        check(c31.newerTick() == 30 && c31.olderTick() == 10, "both timestamps are reported");
        check(c31.samples().size() == 2, "changed columns are listed");
        Comparison c32 = h.compare(0, 0, 3, 2);
        check(c32.changed() == 1 && c32.refined() == 0 && c32.unchanged() == 3, "v3 against v2: one change, three unchanged");
        check(h.compare(0, 0, 3, 9) == null && h.compare(5, 5, 1, 1) == null, "unknown versions and cells give no comparison");
    }

    private static void testRetention() {
        IntelligenceHistory h = new IntelligenceHistory();
        for (int i = 0; i < 8; i++) h.record(one(0, 0, 60 + i, 10 + i, Provenance.PROBE));
        HistoryCell cell = h.cell(0, 0);
        check(cell.versions().size() == IntelligenceHistory.MAX_VERSIONS, "five versions are kept");
        check(cell.versions().get(0).number() == 4 && cell.latestVersion().number() == 8, "the oldest three were dropped");
        check(cell.versions().get(0).undo() == null, "the oldest retained version has no reverse diff");
        check(cell.reconstruct(3) == null && cell.reconstruct(1) == null, "dropped versions are not reconstructable");
        check(cell.reconstruct(4).get(0) == 60 + 3 + 66, "retained versions still are");
        check(h.compare(0, 0, 8, 4).changed() == 1, "and can be compared");

        IntelligenceHistory many = new IntelligenceHistory();
        for (int i = 0; i < IntelligenceHistory.MAX_CELLS + 5; i++) many.record(one(i * 100, 0, 70, i, Provenance.PROBE));
        check(many.cells().size() == IntelligenceHistory.MAX_CELLS, "the cell count is capped");
        check(many.cell(0, 0) == null && many.cell(IntelligenceHistory.MAX_CELLS + 4, 0) != null, "the least recently touched cell is dropped first");
    }

    private static void testCellBoundaries() {
        check(IntelligenceHistory.cellOf(0) == 0 && IntelligenceHistory.cellOf(99) == 0 && IntelligenceHistory.cellOf(100) == 1, "positive cells");
        check(IntelligenceHistory.cellOf(-1) == -1 && IntelligenceHistory.cellOf(-100) == -1 && IntelligenceHistory.cellOf(-101) == -2, "negative cells floor correctly");
        check(IntelligenceHistory.localIndex(-1, -1) == 99 * 100 + 99 && IntelligenceHistory.localIndex(100, 100) == 0, "local indices wrap");
        IntelligenceHistory h = new IntelligenceHistory();
        int[] top = new int[4];
        java.util.Arrays.fill(top, 70);
        List<IntelligenceHistory.Update> updates = h.record(obs(99, -1, 2, 2, top, 5, Provenance.PROBE));
        check(updates.size() == 4, "a grid across a corner touches four cells");
        check(h.cell(0, -1) != null && h.cell(1, -1) != null && h.cell(0, 0) != null && h.cell(1, 0) != null, "each cell got its columns");
        check(h.cell(0, -1).latest().containsKey(IntelligenceHistory.localIndex(99, 99)), "column (99,-1) lands at local (99,99) of cell (0,-1)");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }

    private static void testSiteSurveyAmends() {
        IntelligenceHistory h = new IntelligenceHistory();
        h.record(one(5, 5, 70, 10, Provenance.PROBE));
        IntelligenceHistory.Update first = h.record(one(5, 5, 72, 20, Provenance.SITE)).get(0);
        check(first.kind() == IntelligenceHistory.Kind.NEW_VERSION && first.version() == 2 && first.discrepancy(), "the first survey change over probe data is a flagged new version");
        IntelligenceHistory.Update again = h.record(one(5, 5, 74, 30, Provenance.SITE)).get(0);
        check(again.kind() == IntelligenceHistory.Kind.AMENDED && again.version() == 2, "a later survey change folds into the same SITE version");
        HistoryCell cell = h.cell(0, 0);
        check(cell.versions().size() == 2, "no extra version was made");
        int index = IntelligenceHistory.localIndex(5, 5);
        check(cell.latest().get(index) == GridCodec.encode(74), "the latest column is the newest survey reading");
        check(cell.reconstruct(1).get(index) == GridCodec.encode(70), "version 1 still reads the probe value, not the first survey value");
        h.record(one(6, 5, 80, 40, Provenance.SITE));
        check(!cell.reconstruct(1).containsKey(IntelligenceHistory.localIndex(6, 5)), "a column first seen by the survey is absent again in version 1");
        check(h.record(one(5, 5, 74, 50, Provenance.SITE)).get(0).kind() == IntelligenceHistory.Kind.CORROBORATED, "an unchanged survey only corroborates");
        for (int i = 0; i < 40; i++) h.record(one(5, 5, 80 + i, 100 + i, Provenance.SITE));
        check(cell.versions().size() == 2, "forty more building changes still use no more versions");
        IntelligenceHistory.Update probe = h.record(one(5, 5, 60, 500, Provenance.PROBE)).get(0);
        check(probe.kind() == IntelligenceHistory.Kind.NEW_VERSION && cell.versions().size() == 3, "a probe after the survey is a normal new version");
        IntelligenceHistory fresh = new IntelligenceHistory();
        check(fresh.record(one(1, 1, 64, 1, Provenance.SITE)).get(0).kind() == IntelligenceHistory.Kind.NEW_CELL, "the survey can start a cell");
        check(fresh.record(one(1, 1, 66, 2, Provenance.SITE)).get(0).kind() == IntelligenceHistory.Kind.AMENDED, "and amends it in place");
    }
}
