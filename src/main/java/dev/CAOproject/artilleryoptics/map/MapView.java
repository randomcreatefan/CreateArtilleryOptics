// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Pan, zoom, layers and selection of the Coordinator's tactical map. Pure state and arithmetic. North is up: world -Z is the top
 * of the screen, +X is to the right. Zoom is a fixed ladder of blocks-per-pixel steps; zooming keeps the world point under the
 * cursor where it is.
 */
public final class MapView {
    /**
     * Independently toggleable map layers. The terrain itself is deliberately absent: it is the map's background and is always
     * drawn (a map with no information on it is not a useful thing to build towards). Each layer here gets a toggle button.
     */
    public enum Layer { CANNONS, BEARINGS, RANGES, GRID, ORDERS, DEPLOYMENTS }

    public static final double[] BLOCKS_PER_PIXEL = {0.25, 0.5, 1, 2, 4, 8, 16, 32};

    private double centerX;
    private double centerZ;
    private int zoom = 4;
    private int width = 1;
    private int height = 1;
    /** Layers that are on when the map opens: every drawable layer except the Spotter deployment markers. */
    private static Set<Layer> defaultLayers() {
        Set<Layer> on = EnumSet.allOf(Layer.class);
        on.remove(Layer.DEPLOYMENTS);
        return on;
    }

    private final Set<Layer> layers = defaultLayers();
    private int selected = -1;

    public void setViewport(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
    }

    public double centerX() { return centerX; }
    public double centerZ() { return centerZ; }
    public void setCenter(double x, double z) { centerX = x; centerZ = z; }
    public double blocksPerPixel() { return BLOCKS_PER_PIXEL[zoom]; }
    public int zoomIndex() { return zoom; }

    public double toScreenX(double worldX) { return width / 2.0 + (worldX - centerX) / blocksPerPixel(); }
    public double toScreenY(double worldZ) { return height / 2.0 + (worldZ - centerZ) / blocksPerPixel(); }
    public double toWorldX(double screenX) { return centerX + (screenX - width / 2.0) * blocksPerPixel(); }
    public double toWorldZ(double screenY) { return centerZ + (screenY - height / 2.0) * blocksPerPixel(); }

    /** Drags the map by a pixel amount: the content follows the cursor. */
    public void pan(double dxPixels, double dyPixels) {
        centerX -= dxPixels * blocksPerPixel();
        centerZ -= dyPixels * blocksPerPixel();
    }

    /** Positive steps zoom in. The world point under (screenX, screenY) stays under it. Returns whether the zoom changed. */
    public boolean zoomAt(double screenX, double screenY, int steps) {
        double worldX = toWorldX(screenX);
        double worldZ = toWorldZ(screenY);
        int next = Math.max(0, Math.min(BLOCKS_PER_PIXEL.length - 1, zoom - steps));
        if (next == zoom) return false;
        zoom = next;
        centerX = worldX - (screenX - width / 2.0) * blocksPerPixel();
        centerZ = worldZ - (screenY - height / 2.0) * blocksPerPixel();
        return true;
    }

    /** Centres on the bounds and picks the finest zoom that shows all of them with a pixel margin. */
    public void fit(double minX, double minZ, double maxX, double maxZ, int marginPixels) {
        centerX = (minX + maxX) / 2.0;
        centerZ = (minZ + maxZ) / 2.0;
        double spanX = Math.max(1.0, maxX - minX);
        double spanZ = Math.max(1.0, maxZ - minZ);
        for (int i = 0; i < BLOCKS_PER_PIXEL.length; i++) {
            zoom = i;
            if (spanX / BLOCKS_PER_PIXEL[i] <= width - 2 * marginPixels && spanZ / BLOCKS_PER_PIXEL[i] <= height - 2 * marginPixels) return;
        }
    }

    public boolean layerOn(Layer layer) { return layers.contains(layer); }

    public boolean toggle(Layer layer) {
        if (!layers.remove(layer)) layers.add(layer);
        return layers.contains(layer);
    }

    public int selected() { return selected; }
    public void select(int index) { selected = index; }

    /** Index of the nearest screen point within {@code maxPixels} of (screenX, screenY), or -1. Points are {x, y} in screen pixels. */
    public static int nearest(List<double[]> points, double screenX, double screenY, double maxPixels) {
        int best = -1;
        double bestDistance = maxPixels;
        for (int i = 0; i < points.size(); i++) {
            double d = Math.hypot(points.get(i)[0] - screenX, points.get(i)[1] - screenY);
            if (d <= bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return best;
    }
}
