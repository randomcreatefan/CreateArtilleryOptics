// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

/**
 * Colours of the Coordinator map's terrain. A hypsometric ramp (the atlas convention): deep teal for ground far below the
 * reference cannon, through green, tan and brown, to pale grey for ground far above it. Height is cut into steps of
 * {@link #STEP} blocks and every step is its own colour, so neighbouring heights read as different colours instead of
 * a smooth blue-grey gradient. {@link #relief} adds a light-from-the-north-west factor on top so slopes show as shape.
 * Pure arithmetic, unit-tested in map/MapSelfTest.
 */
public final class TerrainPalette {
    /** Blocks per colour step. */
    public static final int STEP = 6;
    /** Heights beyond this many blocks from the reference are drawn as the end colours. */
    public static final int RANGE = 72;

    // Low to high. Hue changes along the whole ramp, so no stretch of it is a single shade.
    private static final int[] RAMP = {
        0x0F3D4A, // far below: deep teal
        0x1B6A78,
        0x2A8A7A,
        0x3C9C5A, // lower ground: green
        0x62B24A,
        0x98C24E, // near the cannon: yellow-green
        0xCDC468,
        0xD9A95A, // above: tan
        0xBE7D45,
        0x93603C, // high: brown
        0x7A6A60,
        0xB5AEA8, // far above: grey
        0xF2F0EC  // peaks
    };

    private TerrainPalette() {}

    /** Number of colour steps between the lowest and the highest colour. */
    public static int steps() { return RAMP.length; }

    /** Opaque ARGB for ground {@code relativeY} blocks above (positive) or below the reference. */
    public static int color(double relativeY) {
        double clamped = Math.max(-RANGE, Math.min(RANGE, relativeY));
        int step = (int) Math.floor((clamped + RANGE) / (2.0 * RANGE) * RAMP.length);
        return 0xFF000000 | RAMP[Math.max(0, Math.min(RAMP.length - 1, step))];
    }

    /**
     * Scales a colour by how the ground tilts: {@code rise} is the height gain towards the south-east (east neighbour plus
     * south neighbour minus twice this column). Ground that rises away from the light's side is lit, ground that falls is shaded.
     */
    public static int relief(int argb, double rise) {
        double factor = 1.0 + Math.max(-0.35, Math.min(0.35, rise * 0.045));
        int r = clampChannel(((argb >> 16) & 0xFF) * factor);
        int g = clampChannel(((argb >> 8) & 0xFF) * factor);
        int b = clampChannel((argb & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Colour of the i-th step of the ramp, for drawing a legend. */
    public static int stepColor(int index) {
        return 0xFF000000 | RAMP[Math.max(0, Math.min(RAMP.length - 1, index))];
    }

    private static int clampChannel(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }
}
