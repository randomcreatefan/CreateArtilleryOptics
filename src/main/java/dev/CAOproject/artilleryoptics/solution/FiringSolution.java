// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

/** One way to reach a target: the low (flat) or high (lofted) elevation, its flight time, and the sideways scatter to expect. */
public record FiringSolution(Branch branch, double elevationDegrees, double flightTicks, double lateralScatterBlocks) {
    public enum Branch { LOW, HIGH }

    public double flightSeconds() { return flightTicks / 20.0; }
}
