// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Which Coordinator history cells go to a Designator's radar: the 100 x 100 cells that come within the radar's reach of the cannon,
 * nearest first, until the column budget or the cell limit is used up. A cell that does not fit ends the selection, so what is
 * sent is always the nearest part of the picture, never a scattered one. Pure and unit-tested (recon/RadarSelfTest).
 */
public final class IntelSelection {
    public static final int CELL = 100;

    public record Candidate(int cellX, int cellZ, int columns) {}

    private IntelSelection() {}

    /** Distance in blocks from (x, z) to the cell's square; 0 inside it. */
    public static double distanceTo(Candidate c, double x, double z) {
        double dx = Math.max(Math.max(c.cellX() * (double) CELL - x, 0.0), x - (c.cellX() + 1) * (double) CELL);
        double dz = Math.max(Math.max(c.cellZ() * (double) CELL - z, 0.0), z - (c.cellZ() + 1) * (double) CELL);
        return Math.hypot(dx, dz);
    }

    /** Indices into {@code cells}, nearest first. Cells with no columns are never selected. */
    public static List<Integer> select(List<Candidate> cells, double x, double z, double radius, int maxColumns, int maxCells) {
        List<Integer> within = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).columns() > 0 && distanceTo(cells.get(i), x, z) <= radius) within.add(i);
        }
        within.sort(Comparator.comparingDouble((Integer i) -> distanceTo(cells.get(i), x, z)).thenComparingInt(i -> i));
        List<Integer> chosen = new ArrayList<>();
        int used = 0;
        for (int i : within) {
            if (chosen.size() >= maxCells || used + cells.get(i).columns() > maxColumns) break;
            used += cells.get(i).columns();
            chosen.add(i);
        }
        return chosen;
    }
}
