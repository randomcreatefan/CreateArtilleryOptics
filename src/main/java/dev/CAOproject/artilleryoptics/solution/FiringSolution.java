package dev.CAOproject.artilleryoptics.solution;

/** One way to reach a target: the low (flat) or high (lofted) elevation, its flight time, and the sideways scatter to expect. */
public record FiringSolution(Branch branch, double elevationDegrees, double flightTicks, double lateralScatterBlocks) {
    public enum Branch { LOW, HIGH }

    public double flightSeconds() { return flightTicks / 20.0; }
}
