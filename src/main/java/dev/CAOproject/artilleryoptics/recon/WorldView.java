package dev.CAOproject.artilleryoptics.recon;

/** Read-only view of the world used by the collector. Implementations must never load chunks. */
@FunctionalInterface
public interface WorldView {
    BlockCell cellAt(int x, int y, int z);
}
