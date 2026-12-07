// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.hud.SliceModel;

/** Client-side holder of the Y slice's sideways position. NOT compiled or tested through Loom yet. */
public final class SliceState {
    private static final SliceModel MODEL = new SliceModel();

    private SliceState() {}

    public static SliceModel model() { return MODEL; }

    /** Ctrl+scroll: moves the slice. Returns whether it moved. */
    public static boolean scroll(int notches) { return MODEL.scroll(notches); }
}
