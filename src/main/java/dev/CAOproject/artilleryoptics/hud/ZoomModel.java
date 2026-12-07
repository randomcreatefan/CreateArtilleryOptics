// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * Zoom of the sight overlay: scroll steps through fixed magnifications. The field of view narrows the way a lens does
 * (the tangent of the half-angle divides by the magnification), so one mil on screen keeps its true size; the reticle
 * reads the effective field of view from here.
 */
public final class ZoomModel {
    public static final int[] LEVELS = {1, 2, 3, 4, 6, 8, 10};

    private int index;

    public int magnification() { return LEVELS[index]; }

    /** One step toward more magnification; false at the end. */
    public boolean zoomIn() {
        if (index >= LEVELS.length - 1) return false;
        index++;
        return true;
    }

    /** One step toward less magnification; false at the end. */
    public boolean zoomOut() {
        if (index <= 0) return false;
        index--;
        return true;
    }

    public void reset() { index = 0; }

    /** Vertical field of view in degrees after zooming by {@code magnification}. */
    public static double effectiveFov(double fovDegrees, int magnification) {
        if (magnification <= 1) return fovDegrees;
        double half = Math.toRadians(fovDegrees) / 2.0;
        return Math.toDegrees(2.0 * Math.atan(Math.tan(half) / magnification));
    }
}
