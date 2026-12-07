// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.hud.ZoomModel;

/** Client-side holder of the overlay's zoom. NOT compiled or tested through Loom yet. */
public final class ZoomState {
    private static final ZoomModel MODEL = new ZoomModel();

    private ZoomState() {}

    public static int magnification() { return MODEL.magnification(); }

    /** Scroll: positive zooms in, negative zooms out. */
    public static void scroll(double vertical) {
        if (vertical > 0.0) MODEL.zoomIn();
        else if (vertical < 0.0) MODEL.zoomOut();
    }

    public static void reset() { MODEL.reset(); }
}
