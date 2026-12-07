// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/**
 * The scope view of the overlay: everything outside a circle around the screen centre is blacked out and only the
 * inside of the reticle shows the world, like a gun sight. Pure geometry, computed per pixel row so the circle can be
 * drawn at real screen resolution instead of in coarse GUI pixels.
 */
public final class ScopeMask {
    /** Radius of the see-through circle as a fraction of the screen height. */
    public static final double RADIUS_FRACTION = 0.34;

    private ScopeMask() {}

    public static double radiusFor(double screenHeight) {
        return RADIUS_FRACTION * screenHeight;
    }

    /**
     * The see-through span of pixel row {@code row}: {x0, x1} with x1 exclusive, clamped to {@code [0, width]}. A pixel is
     * see-through when its centre lies within {@code radius} of (cx, cy). Null when the whole row is blacked out.
     */
    public static int[] hole(int row, double cx, double cy, double radius, int width) {
        double dy = row + 0.5 - cy;
        if (Math.abs(dy) > radius) return null;
        double dx = Math.sqrt(radius * radius - dy * dy);
        int x0 = (int) Math.max(0, Math.ceil(cx - dx - 0.5));
        int x1 = (int) Math.min(width, Math.floor(cx + dx - 0.5) + 1);
        return x0 >= x1 ? null : new int[] {x0, x1};
    }

    /**
     * For a panel on the left of the screen covering the rows {@code top} to {@code bottom}, the x at which the see-through
     * circle starts: nothing left of this x touches the circle in any of those rows. Positive infinity when the rows do not
     * reach the circle at all.
     */
    public static double clearRight(double cx, double cy, double radius, double top, double bottom) {
        if (bottom < cy - radius || top > cy + radius) return Double.POSITIVE_INFINITY;
        double nearest = (top <= cy && bottom >= cy) ? 0.0 : Math.min(Math.abs(top - cy), Math.abs(bottom - cy));
        return cx - Math.sqrt(Math.max(0.0, radius * radius - nearest * nearest));
    }
}
