// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.bands;

/** The five probe range bands, nearest first. */
public enum RangeBand {
    NEAR("NEAR"), SHORT("SHORT"), MEDIUM("MEDIUM"), LONG("LONG"), EXTENDED("EXTENDED");

    private final String label;

    RangeBand(String label) { this.label = label; }

    public String label() { return label; }

    public static RangeBand of(int index) { return values()[index]; }
}
