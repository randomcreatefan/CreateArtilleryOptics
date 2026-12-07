// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import dev.CAOproject.artilleryoptics.history.HistoryCell;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.recon.GridCodec;
import dev.CAOproject.artilleryoptics.solution.TerrainHeights;

/**
 * A Coordinator's registered intelligence as known terrain: only columns with a recorded surface answer (top face = block Y + 1);
 * a missing cell, a missing column and a "nothing exposed" column are all NaN, so unobserved terrain is never assumed. One dimension
 * only: the caller passes the history of the dimension the cannon is in. Pure.
 */
public final class HistoryTerrainHeights implements TerrainHeights {
    private final IntelligenceHistory history;

    public HistoryTerrainHeights(IntelligenceHistory history) { this.history = history; }

    @Override
    public double topFace(int x, int z) {
        HistoryCell cell = history.cell(IntelligenceHistory.cellOf(x), IntelligenceHistory.cellOf(z));
        if (cell == null) return Double.NaN;
        Integer wire = cell.latest().get(IntelligenceHistory.localIndex(x, z));
        if (wire == null) return Double.NaN;
        int top = GridCodec.decode(wire); // history keeps the wire encoding: 0 unknown, 1 nothing exposed, else y + offset
        if (top <= ColumnGrid.NONE) return Double.NaN;
        return top + 1.0;
    }
}
