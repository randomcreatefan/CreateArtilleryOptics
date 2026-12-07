// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/**
 * Compact integer encoding of one {@link ColumnGrid} cell for the network, so UNKNOWN and NONE (huge sentinel values)
 * cost one byte as varints: 0 = UNKNOWN, 1 = NONE, anything else is the surface y shifted up by {@link #Y_OFFSET}.
 * World y is at least -64, so every surface encodes to 2 or more.
 */
public final class GridCodec {
    public static final int Y_OFFSET = 66;

    private GridCodec() {}

    public static int encode(int cell) {
        if (cell == ColumnGrid.UNKNOWN) return 0;
        if (cell == ColumnGrid.NONE) return 1;
        return cell + Y_OFFSET;
    }

    public static int decode(int wire) {
        if (wire == 0) return ColumnGrid.UNKNOWN;
        if (wire == 1) return ColumnGrid.NONE;
        return wire - Y_OFFSET;
    }
}
