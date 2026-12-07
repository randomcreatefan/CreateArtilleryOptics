// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

/**
 * Maps world columns to radar pixels and back. North is up: world -Z is the top of the radar, +X is to the right, and
 * (centerX, centerZ) is the middle of the square. A pixel covers {@code 2 * radius / size} blocks.
 */
public record RadarProjection(double centerX, double centerZ, double radiusBlocks, int sizePixels) {
    public static final double MIN_RADIUS = 150.0;
    public static final double MAX_RADIUS = 600.0;
    public static final double RADIUS_STEP = 50.0;

    public double blocksPerPixel() { return 2.0 * radiusBlocks / sizePixels; }

    /** Pixel column of a world x, as a fraction (the pixel's integer part is its index). */
    public double pixelX(double worldX) { return (worldX - centerX) / blocksPerPixel() + sizePixels / 2.0; }

    /** Pixel row of a world z (north up: smaller z is nearer the top). */
    public double pixelY(double worldZ) { return (worldZ - centerZ) / blocksPerPixel() + sizePixels / 2.0; }

    /** World x at the centre of pixel column {@code px}. */
    public double worldX(int px) { return centerX + (px + 0.5 - sizePixels / 2.0) * blocksPerPixel(); }

    /** World z at the centre of pixel row {@code py}. */
    public double worldZ(int py) { return centerZ + (py + 0.5 - sizePixels / 2.0) * blocksPerPixel(); }

    public boolean inside(double px, double py) { return px >= 0 && py >= 0 && px < sizePixels && py < sizePixels; }

    /** Radius that fits everything out to {@code maxDistance} blocks, rounded up to {@link #RADIUS_STEP}, within the limits. */
    public static double fitRadius(double maxDistance) {
        if (Double.isNaN(maxDistance) || maxDistance < 0.0) return MIN_RADIUS;
        double rounded = Math.ceil(maxDistance / RADIUS_STEP) * RADIUS_STEP;
        return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, rounded));
    }
}
