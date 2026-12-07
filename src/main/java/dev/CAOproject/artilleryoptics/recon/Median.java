// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.List;

/** Median helper. Empty input has no median, reported as NaN (never as zero). */
public final class Median {
    private Median() {}

    public static double of(List<Double> values) {
        if (values.isEmpty()) return Double.NaN;
        double[] sorted = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        int mid = sorted.length / 2;
        return sorted.length % 2 == 1 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2.0;
    }
}
