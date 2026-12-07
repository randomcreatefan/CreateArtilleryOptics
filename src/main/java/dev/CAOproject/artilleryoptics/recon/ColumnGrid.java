// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/**
 * Per-column result of one sphere scan: for every block column (x, z) of the sphere's bounding square, the highest
 * exposed surface block inside the sphere, or an explicit marker. There is deliberately no "flat" value.
 * <ul>
 * <li>a y value: the highest surface block found in that column within the sphere;</li>
 * <li>{@link #NONE}: every position of the column inside the sphere was readable and none is an exposed surface. The
 * ground may still exist below or above the sphere; this says nothing about it;</li>
 * <li>{@link #UNKNOWN}: some or all of the column could not be read (unloaded chunk, height limit), or the sphere never
 * touches the column.</li>
 * </ul>
 */
public record ColumnGrid(int originX, int originZ, int sizeX, int sizeZ, int[] top) {
    public static final int UNKNOWN = Integer.MIN_VALUE;
    public static final int NONE = Integer.MIN_VALUE + 1;
    public static final ColumnGrid EMPTY = new ColumnGrid(0, 0, 0, 0, new int[0]);

    /** The marker or surface y at a world column, or UNKNOWN when the column is outside this grid. */
    public int at(int x, int z) {
        int dx = x - originX;
        int dz = z - originZ;
        if (dx < 0 || dz < 0 || dx >= sizeX || dz >= sizeZ) return UNKNOWN;
        return top[dx * sizeZ + dz];
    }

    public boolean covers(int x, int z) {
        int dx = x - originX;
        int dz = z - originZ;
        return dx >= 0 && dz >= 0 && dx < sizeX && dz < sizeZ;
    }
}
