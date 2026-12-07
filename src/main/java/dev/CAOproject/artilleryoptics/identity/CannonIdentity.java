// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity;

import dev.CAOproject.artilleryoptics.util.CoordFormat;

/**
 * A cannon's identity: dimension, mount position and the generation of that position. Stored as structured fields; the
 * text form is for display only: {@code <DIMENSION>-<X>-<Y>-<Z>-G<GENERATION>}, with {@code M} for a negative coordinate
 * (so -120 reads M120) and the dimension upper-cased, for example {@code OVERWORLD-M120-64-30-G3}.
 */
public record CannonIdentity(String dimension, int x, int y, int z, int generation) {
    public String format() {
        return dimensionLabel(dimension) + "-" + CoordFormat.of(x) + "-" + CoordFormat.of(y) + "-" + CoordFormat.of(z)
            + "-G" + generation;
    }

    /** minecraft:overworld becomes OVERWORLD; another namespace keeps it: create:x/y becomes CREATE_X_Y. */
    public static String dimensionLabel(String id) {
        String label = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
        return label.replace(':', '_').replace('/', '_').toUpperCase(java.util.Locale.ROOT);
    }
}
