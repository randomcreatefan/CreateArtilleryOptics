// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/** Fixed screen positions of overlay controls, in scaled GUI pixels. */
public final class OverlayLayout {
    public static final int CLOSE_SIZE = 14;
    public static final int CLOSE_MARGIN_RIGHT = 8;
    public static final int CLOSE_TOP = 18;

    private OverlayLayout() {}

    /** The close (X) button: {x0, y0, x1, y1}, x1 and y1 exclusive. Below the top bar, in the top right corner. */
    public static int[] closeButton(int scaledWidth) {
        int x1 = scaledWidth - CLOSE_MARGIN_RIGHT;
        return new int[] {x1 - CLOSE_SIZE, CLOSE_TOP, x1, CLOSE_TOP + CLOSE_SIZE};
    }

    public static boolean hitsCloseButton(int scaledWidth, double x, double y) {
        int[] b = closeButton(scaledWidth);
        return x >= b[0] && x < b[2] && y >= b[1] && y < b[3];
    }
}
