// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * Scans one observation sphere. Surface block = a SOLID block inside the sphere with at least one of its six face
 * neighbours known to be OPEN; the neighbour may lie outside the sphere. A neighbour that is UNKNOWN never counts as
 * open, so a block whose exposure cannot be established is not reported.
 *
 * Median hardness, median blast resistance and the two CBC armor medians are computed over the surface blocks and
 * kept separate. Negative vanilla hardness (unbreakable) is counted but excluded from the hardness median.
 */
public final class ReconCollector {
    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private ReconCollector() {}

    public static SphereScan collect(WorldView view, Vec3d center, double radius) {
        Map<Long, BlockCell> cache = new HashMap<>();
        TreeSet<String> types = new TreeSet<>();
        List<Double> hardness = new ArrayList<>();
        List<Double> blast = new ArrayList<>();
        List<Double> toughness = new ArrayList<>();
        List<Double> cbcHardness = new ArrayList<>();
        int[] counts = new int[4]; // total, unknown, surface, unbreakable

        int[] box = SphereGeometry.bounds(center, radius);
        int size = Math.max(0, box[1] - box[0] + 1);
        int sizeZ = Math.max(0, box[5] - box[4] + 1);
        int[] top = new int[size * sizeZ];
        boolean[] unknownSeen = new boolean[size * sizeZ];
        java.util.Arrays.fill(top, ColumnGrid.NONE);

        SphereGeometry.forEachBlock(center, radius, (x, y, z) -> {
            counts[0]++;
            int column = (x - box[0]) * sizeZ + (z - box[4]);
            BlockCell cell = cell(view, cache, x, y, z);
            if (cell.kind() == BlockCell.Kind.UNKNOWN) {
                counts[1]++;
                unknownSeen[column] = true;
                return;
            }
            if (cell.kind() != BlockCell.Kind.SOLID || !exposed(view, cache, x, y, z)) return;
            if (top[column] == ColumnGrid.NONE || y > top[column]) top[column] = y;

            counts[2]++;
            types.add(cell.blockId());
            if (cell.hardness() < 0.0) counts[3]++;
            else addIfNumber(hardness, cell.hardness());
            addIfNumber(blast, cell.blastResistance());
            addIfNumber(toughness, cell.cbcToughness());
            addIfNumber(cbcHardness, cell.cbcHardness());
        });

        // A column with no surface found is only "nothing exposed" if every cell of it was readable; otherwise it is unknown.
        for (int i = 0; i < top.length; i++) {
            if (unknownSeen[i] && top[i] == ColumnGrid.NONE) top[i] = ColumnGrid.UNKNOWN;
        }
        // Columns the sphere never touches (corners of the bounding square) are unknown too, not "clear".
        boolean[] touched = new boolean[top.length];
        SphereGeometry.forEachBlock(center, radius, (x, y, z) -> touched[(x - box[0]) * sizeZ + (z - box[4])] = true);
        for (int i = 0; i < top.length; i++) if (!touched[i]) top[i] = ColumnGrid.UNKNOWN;

        return new SphereScan(List.copyOf(types), Median.of(hardness), Median.of(blast), Median.of(toughness),
            Median.of(cbcHardness), counts[2], counts[3], counts[1], counts[0],
            new ColumnGrid(box[0], box[4], size, sizeZ, top));
    }

    private static void addIfNumber(List<Double> target, double value) {
        if (!Double.isNaN(value) && !Double.isInfinite(value)) target.add(value);
    }

    private static BlockCell cell(WorldView view, Map<Long, BlockCell> cache, int x, int y, int z) {
        return cache.computeIfAbsent(pack(x, y, z), key -> view.cellAt(x, y, z));
    }

    private static boolean exposed(WorldView view, Map<Long, BlockCell> cache, int x, int y, int z) {
        for (int[] face : FACES) {
            if (cell(view, cache, x + face[0], y + face[1], z + face[2]).kind() == BlockCell.Kind.OPEN) return true;
        }
        return false;
    }

    /** Packs a block position into a map key (26 bits each for x and z, 12 bits for y, like Minecraft's BlockPos). */
    static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }
}
