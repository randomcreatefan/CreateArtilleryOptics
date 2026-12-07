// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history;

import java.util.List;

/**
 * Result of comparing two versions of one cell. "Changed" means a surface height differs (the terrain changed between the two
 * observations, both timestamps are given); "refined" means the newer version knows a column the older one did not, or found
 * a surface where the older one only knew nothing was exposed. Neither is called a contradiction: the server reads ground truth,
 * so differing readings are changes over time. A discrepancy is only flagged on a version whose provenance differs from its
 * predecessor's.
 */
public record Comparison(int newerVersion, long newerTick, int olderVersion, long olderTick,
                         int unchanged, int changed, int refined, List<ChangedColumn> samples) {
    /** A changed column: local index in the cell, surface y before and after. */
    public record ChangedColumn(int localX, int localZ, int olderY, int newerY) {}
}
