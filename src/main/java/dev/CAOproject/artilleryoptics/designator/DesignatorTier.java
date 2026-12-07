// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator;

import java.util.ArrayList;
import java.util.List;

/**
 * Designator tiers. Capacity is one probe per range band per "level": Mk I has 1 per band, Mk II 2, ... Mk V 5, and
 * Heaven's Fury (Mk VI) 6, with five bands. Mk VI is not bought in the upgrade menu; it is crafted from a Mk V.
 */
public enum DesignatorTier {
    MK_I("Mk I", 5, true),
    MK_II("Mk II", 10, true),
    MK_III("Mk III", 15, true),
    MK_IV("Mk IV", 20, true),
    MK_V("Mk V", 25, true),
    MK_VI("Heaven's Fury", 30, false);

    /** Number of probe range bands (Near, Short, Medium, Long, Extended). */
    public static final int BAND_COUNT = 5;

    /** An empty magazine of any capacity refills in this many ticks (30 seconds). */
    public static final int FULL_REFILL_TICKS = 30 * 20;

    private final String displayName;
    private final int capacity;
    private final boolean upgradable;

    DesignatorTier(String displayName, int capacity, boolean upgradable) {
        this.displayName = displayName;
        this.capacity = capacity;
        this.upgradable = upgradable;
    }

    public String displayName() { return displayName; }

    public int capacity() { return capacity; }

    /** False for tiers that are reached by crafting rather than by the upgrade menu. */
    public boolean isUpgradable() { return upgradable; }

    /** Probes this tier gives each range band in the automatic distribution. */
    public int probesPerBand() { return capacity / BAND_COUNT; }

    /** Ticks to recharge one probe: 30 s / capacity. */
    public double rechargeTicksPerProbe() { return FULL_REFILL_TICKS / (double) capacity; }

    public double rechargeSecondsPerProbe() { return rechargeTicksPerProbe() / 20.0; }

    /** The next tier the upgrade menu can buy, or null. */
    public DesignatorTier next() {
        for (DesignatorTier tier : values()) if (tier.upgradable && tier.isHigherThan(this)) return tier;
        return null;
    }

    public boolean isHigherThan(DesignatorTier other) { return ordinal() > other.ordinal(); }

    /** The tiers the upgrade menu offers above this one, in order. */
    public List<DesignatorTier> higherTiers() {
        List<DesignatorTier> result = new ArrayList<>();
        for (DesignatorTier tier : values()) if (tier.upgradable && tier.isHigherThan(this)) result.add(tier);
        return result;
    }
}
