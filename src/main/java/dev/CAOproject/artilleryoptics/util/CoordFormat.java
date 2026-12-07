// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.util;

/** Coordinates are shown in blocks with an "M" prefix standing for minus: -120 reads M120. */
public final class CoordFormat {
    private CoordFormat() {}

    public static String of(double value) {
        long rounded = Math.round(value);
        return rounded < 0 ? "M" + (-rounded) : Long.toString(rounded);
    }
}
