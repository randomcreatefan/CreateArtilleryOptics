// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * Milliradian arithmetic for the sight reticle. One mil is 1/1000 radian, so on screen it spans
 * {@code focalLengthPixels / 1000} pixels, where the focal length follows from the vertical field of view and the
 * screen height. The reticle is a disc with five mil dots in each direction; the dot spacing is the smallest of a fixed
 * set that keeps the dots at least {@link #MIN_DOT_PIXELS} pixels apart, so the reticle stays readable at any field of
 * view or window size, and the HUD prints the spacing in use.
 */
public final class MilScale {
    public static final int DOTS_PER_ARM = 5;
    public static final int MIN_DOT_PIXELS = 5;
    private static final int[] SPACINGS_MILS = {5, 10, 15, 20, 25, 30, 40, 50, 60, 75, 100, 150, 200};

    private MilScale() {}

    /** Pixels spanned by one mil at the centre of the view. */
    public static double pixelsPerMil(double verticalFovDegrees, double screenHeightPixels) {
        if (!(verticalFovDegrees > 0.0 && verticalFovDegrees < 180.0) || !(screenHeightPixels > 0.0)) return 0.0;
        double focalPixels = (screenHeightPixels / 2.0) / Math.tan(Math.toRadians(verticalFovDegrees) / 2.0);
        return focalPixels / 1000.0;
    }

    /** The smallest dot spacing, in mils, whose pixel spacing is at least {@link #MIN_DOT_PIXELS}; the largest if none is. */
    public static int spacingMils(double pixelsPerMil) {
        for (int mils : SPACINGS_MILS) if (mils * pixelsPerMil >= MIN_DOT_PIXELS) return mils;
        return SPACINGS_MILS[SPACINGS_MILS.length - 1];
    }

    /** Pixel offsets of the dots along one arm, nearest first: spacing, 2 x spacing, ... {@link #DOTS_PER_ARM} x spacing. */
    public static int[] dotOffsets(int spacingMils, double pixelsPerMil) {
        int[] offsets = new int[DOTS_PER_ARM];
        for (int i = 0; i < DOTS_PER_ARM; i++) offsets[i] = (int) Math.round((i + 1) * spacingMils * pixelsPerMil);
        return offsets;
    }

    /** Radius of the reticle disc in pixels: it passes just beyond the outermost dot. */
    public static int discRadius(int spacingMils, double pixelsPerMil) {
        return (int) Math.round((DOTS_PER_ARM + 0.5) * spacingMils * pixelsPerMil);
    }

    /** As {@link #spacingMils(double)} with a caller-chosen minimum pixel spacing (real pixels when drawing at full resolution). */
    public static int spacingMils(double pixelsPerMil, double minPixels) {
        for (int mils : SPACINGS_MILS) if (mils * pixelsPerMil >= minPixels) return mils;
        return SPACINGS_MILS[SPACINGS_MILS.length - 1];
    }

    /** Every dot offset along one arm, nearest first, while it still lies within {@code maxRadius} pixels of the centre. */
    public static int[] dotOffsets(int spacingMils, double pixelsPerMil, double maxRadius) {
        double step = spacingMils * pixelsPerMil;
        if (!(step > 0.0)) return new int[0];
        int count = (int) Math.floor(maxRadius / step);
        int[] offsets = new int[Math.max(0, count)];
        for (int i = 0; i < offsets.length; i++) offsets[i] = (int) Math.round((i + 1) * step);
        return offsets;
    }
}
