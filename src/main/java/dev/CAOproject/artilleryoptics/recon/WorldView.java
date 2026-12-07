// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/** Read-only view of the world used by the collector. Implementations must never load chunks. */
@FunctionalInterface
public interface WorldView {
    BlockCell cellAt(int x, int y, int z);
}
