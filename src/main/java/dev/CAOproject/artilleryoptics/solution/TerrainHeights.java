// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

/**
 * Known terrain heights for the clearance check. Only terrain that was actually probed or scanned may be reported: a column nobody
 * observed must answer NaN, never a guess, so an unobserved mountain can never block (or clear) a shot.
 */
@FunctionalInterface
public interface TerrainHeights {
    /** Height of the top face of the highest known solid block in the column (block Y + 1), or NaN when the column is not known. */
    double topFace(int x, int z);
}
