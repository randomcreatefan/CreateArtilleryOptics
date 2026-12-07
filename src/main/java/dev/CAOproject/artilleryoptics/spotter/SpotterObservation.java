// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter;

import java.util.UUID;

/**
 * One Spotter scan as the Coordinator keeps it: where, in which dimension, by which Spotter and deploying player, when (world tick
 * and wall clock), what was found, and how much of the sphere could be read. Provenance is always SPOTTER. The terrain itself goes into
 * the intelligence history; this record is the log entry.
 */
public record SpotterObservation(String spotterId, UUID player, String dimension, double x, double y, double z, long tick, long wallMillis,
                                 int surfaceBlocks, int unknownBlocks, int totalBlocks) {
    /** Coverage: the fraction of the sphere that was loaded and read. Defined this way because trusted server reads have no other natural uncertainty. */
    public double confidence() {
        return totalBlocks <= 0 ? 0.0 : 1.0 - (double) unknownBlocks / totalBlocks;
    }
}
