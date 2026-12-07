// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/** Colour of an observed surface on the radar, by height relative to the cannon: lower is darker, higher is lighter. */
public final class HeightShade {
    public static final double RANGE = 64.0;

    private HeightShade() {}

    /** Opaque ARGB for a surface {@code relativeY} blocks above (positive) or below the cannon. */
    public static int color(double relativeY) {
        double clamped = Math.max(-RANGE, Math.min(RANGE, relativeY));
        double t = (clamped + RANGE) / (2.0 * RANGE);
        int r = (int) Math.round(40 + 130 * t);
        int g = (int) Math.round(70 + 150 * t);
        int b = (int) Math.round(90 + 110 * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int brightness(int argb) {
        return ((argb >> 16) & 0xFF) + ((argb >> 8) & 0xFF) + (argb & 0xFF);
    }
}
