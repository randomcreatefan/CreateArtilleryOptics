// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.List;

/**
 * Result of scanning one sphere. Counts always add up to what was examined, so unknown space stays visible:
 * {@code unknownBlocks} positions could not be read, and nothing is inferred about them.
 *
 * @param blockTypes          deduplicated block ids of the surface blocks, sorted alphabetically (no counts)
 * @param surfaceBlocks       solid blocks with at least one face-adjacent neighbour known to be open
 * @param unbreakableBlocks   surface blocks with negative vanilla hardness; excluded from the hardness median
 * @param unknownBlocks       sphere positions that could not be read
 * @param totalBlocks         every position inside the sphere
 * @param median*             NaN when no surface block provided that value
 */
public record SphereScan(
    List<String> blockTypes,
    double medianHardness,
    double medianBlastResistance,
    double medianCbcToughness,
    double medianCbcHardness,
    int surfaceBlocks,
    int unbreakableBlocks,
    int unknownBlocks,
    int totalBlocks,
    ColumnGrid columns
) {
    /** Convenience for callers that do not have column data. */
    public SphereScan(List<String> blockTypes, double medianHardness, double medianBlastResistance,
                      double medianCbcToughness, double medianCbcHardness, int surfaceBlocks, int unbreakableBlocks,
                      int unknownBlocks, int totalBlocks) {
        this(blockTypes, medianHardness, medianBlastResistance, medianCbcToughness, medianCbcHardness, surfaceBlocks,
            unbreakableBlocks, unknownBlocks, totalBlocks, ColumnGrid.EMPTY);
    }
}
