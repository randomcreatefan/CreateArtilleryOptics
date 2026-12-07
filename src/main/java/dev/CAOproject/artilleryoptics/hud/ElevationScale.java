// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * The bore-elevation scale of the HUD. CBC cannons cannot be raised above +60 degrees, so neither the number shown nor
 * the pointer may ever exceed it, whatever the raw angle: the HUD must not suggest an orientation the cannon cannot take.
 * Depression (negative elevation) is shown as the number but the pointer rests at 0, because the dial starts there.
 */
public final class ElevationScale {
    public static final double MAX_DEGREES = 60.0;
    public static final double MIN_POINTER_DEGREES = 0.0;

    private ElevationScale() {}

    /** The number to print: never above the maximum. */
    public static double display(double rawDegrees) {
        return Math.min(rawDegrees, MAX_DEGREES);
    }

    /** Where the pointer sits on the dial, between 0 and the maximum. */
    public static double pointer(double rawDegrees) {
        return Math.max(MIN_POINTER_DEGREES, Math.min(rawDegrees, MAX_DEGREES));
    }

    /** True when the raw reading is outside what the cannon can do (above the maximum). */
    public static boolean beyondLimit(double rawDegrees) {
        return rawDegrees > MAX_DEGREES;
    }
}
