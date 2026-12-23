// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The geometry of the automatic site survey (patch 0022b): a disc of ground around a registered cannon, read one 16 x 16 chunk at a
 * time, nearest chunks first. The disc is as wide as the cannon's own envelope start (where the first probe can land), so the ground
 * a player builds on is on the map without firing anything. Pure: the world is reached only through {@link HeightSource}.
 */
public final class SiteSurvey {
    public static final double MIN_RADIUS = 32.0;
    public static final double DEFAULT_RADIUS = 64.0;
    public static final double HARD_MAX_RADIUS = 160.0;

    private SiteSurvey() {}

    /** The y of the top surface block of a column, or {@link ColumnGrid#UNKNOWN} when it cannot be read (unloaded, nothing there). */
    @FunctionalInterface
    public interface HeightSource {
        int topBlockY(int x, int z);
    }

    /** Disc radius: the envelope start when there is a usable envelope, else {@link #DEFAULT_RADIUS}; never below 32 nor above the cap (itself at most 160). */
    public static double radiusFor(boolean envelopeUsable, double envelopeMinRange, double maxRadius) {
        double max = Math.max(MIN_RADIUS, Math.min(maxRadius, HARD_MAX_RADIUS));
        double r = envelopeUsable && !Double.isNaN(envelopeMinRange) ? envelopeMinRange : DEFAULT_RADIUS;
        return Math.max(MIN_RADIUS, Math.min(r, max));
    }

    /** The chunks (chunkX, chunkZ) whose area touches the disc, the nearest to the centre first. */
    public static List<int[]> chunksFor(double centerX, double centerZ, double radius) {
        int minX = (int) Math.floor((centerX - radius) / 16.0);
        int maxX = (int) Math.floor((centerX + radius) / 16.0);
        int minZ = (int) Math.floor((centerZ - radius) / 16.0);
        int maxZ = (int) Math.floor((centerZ + radius) / 16.0);
        List<int[]> out = new ArrayList<>();
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                double nx = Math.max(cx * 16.0, Math.min(centerX, cx * 16.0 + 16.0));
                double nz = Math.max(cz * 16.0, Math.min(centerZ, cz * 16.0 + 16.0));
                if ((nx - centerX) * (nx - centerX) + (nz - centerZ) * (nz - centerZ) <= radius * radius) out.add(new int[] {cx, cz});
            }
        }
        out.sort(Comparator.<int[]>comparingDouble(c -> {
            double dx = c[0] * 16.0 + 8.0 - centerX;
            double dz = c[1] * 16.0 + 8.0 - centerZ;
            return dx * dx + dz * dz;
        }).thenComparingInt(c -> c[0]).thenComparingInt(c -> c[1]));
        return out;
    }

    /** One chunk as a column grid: columns inside the disc are read, the rest are UNKNOWN so they never touch the history. */
    public static ColumnGrid grid(int chunkX, int chunkZ, double centerX, double centerZ, double radius, HeightSource heights) {
        int[] top = new int[16 * 16];
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunkX * 16 + dx;
                int z = chunkZ * 16 + dz;
                double ox = x + 0.5 - centerX;
                double oz = z + 0.5 - centerZ;
                top[dx * 16 + dz] = ox * ox + oz * oz <= radius * radius ? heights.topBlockY(x, z) : ColumnGrid.UNKNOWN;
            }
        }
        return new ColumnGrid(chunkX * 16, chunkZ * 16, 16, 16, top);
    }

    /** Columns of the grid that carry a surface. */
    public static int knownColumns(ColumnGrid grid) {
        int n = 0;
        for (int v : grid.top()) if (v != ColumnGrid.UNKNOWN && v != ColumnGrid.NONE) n++;
        return n;
    }

    public static Sweep sweep(double centerX, double centerZ, double radius) {
        return new Sweep(centerX, centerZ, radius, chunksFor(centerX, centerZ, radius));
    }

    /** One pass over the disc: hands out its chunks one by one, nearest first. */
    public static final class Sweep {
        private final double centerX;
        private final double centerZ;
        private final double radius;
        private final List<int[]> chunks;
        private int next;

        Sweep(double centerX, double centerZ, double radius, List<int[]> chunks) {
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.radius = radius;
            this.chunks = chunks;
        }

        public double centerX() { return centerX; }
        public double centerZ() { return centerZ; }
        public double radius() { return radius; }
        public int size() { return chunks.size(); }
        public boolean done() { return next >= chunks.size(); }
        public int[] poll() { return done() ? null : chunks.get(next++); }
    }
}
