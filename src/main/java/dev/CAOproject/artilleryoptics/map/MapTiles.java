// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import java.util.Arrays;
import java.util.Map;

/**
 * Aggregation of one 100 x 100 cell's columns into coarser tiles so the map can draw a bounded number of rectangles at any zoom.
 * Values are GridCodec encodings (0 unknown, 1 nothing exposed, y + 66 for a surface); a tile keeps the highest value in it, which
 * is a surface over nothing-exposed over unknown, and the highest surface among surfaces. A tile with no column at all is ABSENT.
 */
public final class MapTiles {
    public static final int ABSENT = Integer.MIN_VALUE;

    private MapTiles() {}

    /** Tile edge in blocks (1, 4 or 16) so that a tile covers at least about one pixel at {@code blocksPerPixel}. */
    public static int tileFor(double blocksPerPixel) {
        if (blocksPerPixel <= 1.0) return 1;
        if (blocksPerPixel <= 4.0) return 4;
        return 16;
    }

    public static int tilesPerSide(int tile) { return (GridRef.CELL + tile - 1) / tile; }

    /** Tiles indexed [tileX * side + tileZ]; the cell's local index is localX * 100 + localZ. */
    public static int[] aggregate(Map<Integer, Integer> columns, int tile) {
        int side = tilesPerSide(tile);
        int[] tiles = new int[side * side];
        Arrays.fill(tiles, ABSENT);
        for (Map.Entry<Integer, Integer> e : columns.entrySet()) {
            int localX = e.getKey() / GridRef.CELL;
            int localZ = e.getKey() % GridRef.CELL;
            int index = (localX / tile) * side + (localZ / tile);
            if (e.getValue() > tiles[index]) tiles[index] = e.getValue();
        }
        return tiles;
    }
}
