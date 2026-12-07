// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import dev.CAOproject.artilleryoptics.recon.TerrainMap;

/** Adapts the recon terrain map: only SURFACE columns are known; unknown, nothing-exposed and unavailable columns stay NaN. */
public final class TerrainMapHeights implements TerrainHeights {
    private final TerrainMap map;

    public TerrainMapHeights(TerrainMap map) { this.map = map; }

    @Override
    public double topFace(int x, int z) {
        TerrainMap.Column column = map.column(x, z);
        return column.state() == TerrainMap.State.SURFACE ? column.topY() + 1.0 : Double.NaN;
    }
}
