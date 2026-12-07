// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.bands;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The ground height the band planner lands its probes on. One number for the whole salvo: the median of the surface
 * heights sampled on rings around the cannon, so a pillar, a hole or a tree under or beside the muzzle does not move it.
 * The Minecraft layer reads the heights; this class only chooses the sample points and the median. Pure.
 */
public final class TerrainReference {
    public static final double[] RING_RADII = {6.0, 12.0, 18.0};
    public static final int POINTS_PER_RING = 8;

    private TerrainReference() {}

    /** Horizontal offsets {dx, dz} of every sample point, relative to the cannon. */
    public static List<double[]> offsets() {
        List<double[]> offsets = new ArrayList<>();
        for (double radius : RING_RADII) {
            for (int i = 0; i < POINTS_PER_RING; i++) {
                double angle = 2.0 * Math.PI * i / POINTS_PER_RING;
                offsets.add(new double[] {radius * Math.cos(angle), radius * Math.sin(angle)});
            }
        }
        return offsets;
    }

    /** Median of the heights that are numbers; NaN (unloaded terrain) is skipped. NaN when none is. */
    public static double median(double[] heights) {
        double[] known = Arrays.stream(heights).filter(h -> !Double.isNaN(h)).sorted().toArray();
        if (known.length == 0) return Double.NaN;
        int mid = known.length / 2;
        return known.length % 2 == 1 ? known[mid] : (known[mid - 1] + known[mid]) / 2.0;
    }

    /** Landing plane relative to the muzzle: the reference ground height minus the muzzle height, or 0 (muzzle level) when unknown. */
    public static double altitudeRelativeToMuzzle(double groundHeight, double muzzleHeight) {
        return Double.isNaN(groundHeight) ? 0.0 : groundHeight - muzzleHeight;
    }
}
