// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * Geometry of the bore-elevation dial's backing. The gauge covers 0 to {@link ElevationScale#MAX_DEGREES} degrees, so the
 * darkened backing must be that sector only; a full quarter disc would overshoot the 60 degree line. The dial's zero
 * points left from the origin, so a pixel at horizontal offset {@code dx} to the left and height {@code dy} above the
 * origin lies at angle atan(dy / dx).
 */
public final class DialGeometry {
    private DialGeometry() {}

    /**
     * For a pixel row {@code dy} above the baseline, the horizontal offsets (to the left of the origin) between which the
     * sector 0..{@code maxDegrees} of radius {@code radius} is filled: {minDx, maxDx}. Null when the row is above the
     * sector's top.
     */
    public static double[] rowSpan(double dy, double radius, double maxDegrees) {
        if (dy < 0.0 || dy > radius) return null;
        double maxDx = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
        double minDx = dy / Math.tan(Math.toRadians(maxDegrees));
        return minDx > maxDx ? null : new double[] {minDx, maxDx};
    }
}
