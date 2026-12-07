// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.bands;

import java.util.Arrays;

/**
 * How many probes each band receives. Automatic distribution splits a count evenly; a count that is not a multiple of
 * five (a partly recharged magazine) hands the remainder to the middle bands first (Medium, Short, Long, Near,
 * Extended) so coverage stays centred. Manual allocation is a later feature; this type is already shaped for it: any
 * non-negative counts are valid as long as they do not exceed the magazine, and zero in a band is fine.
 */
public record BandAllocation(int[] counts) {
    private static final int[] REMAINDER_ORDER = {2, 1, 3, 0, 4};

    public BandAllocation {
        if (counts.length != RangeBand.values().length) throw new IllegalArgumentException("one count per band");
        counts = counts.clone();
        for (int c : counts) if (c < 0) throw new IllegalArgumentException("counts cannot be negative");
    }

    public static BandAllocation automatic(int probes) {
        int bands = RangeBand.values().length;
        int[] counts = new int[bands];
        Arrays.fill(counts, probes / bands);
        for (int i = 0; i < probes % bands; i++) counts[REMAINDER_ORDER[i]]++;
        return new BandAllocation(counts);
    }

    public int total() { return Arrays.stream(counts).sum(); }

    public int count(RangeBand band) { return counts[band.ordinal()]; }

    public boolean fits(int capacity) { return total() <= capacity; }

    @Override
    public int[] counts() { return counts.clone(); }
}
