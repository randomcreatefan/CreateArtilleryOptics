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
