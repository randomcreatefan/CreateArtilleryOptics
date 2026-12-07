// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * Geometry of the vertical (Y) slice. The slice plane contains the bore's compass bearing (0 = north = -Z, 90 = east = +X,
 * clockwise), offset sideways from the cannon by {@code lateral} blocks, positive to the right of the bore. Pure maths.
 */
public final class SliceGeometry {
    private SliceGeometry() {}

    public record Line(double x0, double z0, double x1, double z1) {}

    /** Unit vector along the bearing, in (x, z). */
    private static double[] forward(double bearingDegrees) {
        double b = Math.toRadians(bearingDegrees);
        return new double[] {Math.sin(b), -Math.cos(b)};
    }

    /** Unit vector to the right of the bearing, in (x, z). */
    private static double[] right(double bearingDegrees) {
        double b = Math.toRadians(bearingDegrees);
        return new double[] {Math.cos(b), Math.sin(b)};
    }

    /** Compass bearing (0 = north = -Z, 90 = east = +X) of a horizontal heading (x, z), in 0 to 360. */
    public static double bearingOf(double headingX, double headingZ) {
        double degrees = Math.toDegrees(Math.atan2(headingX, -headingZ));
        return degrees < 0.0 ? degrees + 360.0 : degrees;
    }

    /** The line the slice is cut along: starts beside the cannon, runs {@code length} blocks along the bearing. */
    public static Line line(double cannonX, double cannonZ, double bearingDegrees, double lateral, double length) {
        double[] f = forward(bearingDegrees);
        double[] r = right(bearingDegrees);
        double x0 = cannonX + r[0] * lateral;
        double z0 = cannonZ + r[1] * lateral;
        return new Line(x0, z0, x0 + f[0] * length, z0 + f[1] * length);
    }

    /** How far right of the bore line (through the cannon) a world point lies. */
    public static double lateralOf(double cannonX, double cannonZ, double bearingDegrees, double x, double z) {
        double[] r = right(bearingDegrees);
        return (x - cannonX) * r[0] + (z - cannonZ) * r[1];
    }

    /** How far along the bearing a world point lies from the cannon. */
    public static double alongOf(double cannonX, double cannonZ, double bearingDegrees, double x, double z) {
        double[] f = forward(bearingDegrees);
        return (x - cannonX) * f[0] + (z - cannonZ) * f[1];
    }

    /**
     * Vertical window {low, high} (blocks relative to the cannon) for drawing: always includes the cannon's own height,
     * is padded, and is at least {@code minSpan} tall so a flat field does not magnify to noise.
     */
    public static double[] verticalWindow(double lowestSurface, double highestSurface, double minSpan) {
        double low = Math.min(lowestSurface, 0.0);
        double high = Math.max(highestSurface, 0.0);
        double pad = Math.max(4.0, (high - low) * 0.08);
        low -= pad;
        high += pad;
        if (high - low < minSpan) {
            double extra = (minSpan - (high - low)) / 2.0;
            low -= extra;
            high += extra;
        }
        return new double[] {low, high};
    }
}
