package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.hud.OverlayModel;
import net.minecraft.client.MinecraftClient;

/** Client-side holder of the sight overlay state. NOT compiled or tested through Loom yet. */
public final class OverlayState {
    private static final OverlayModel MODEL = new OverlayModel();

    private OverlayState() {}

    public static boolean isOpen() { return MODEL.isOpen(); }

    public static void open(boolean holdingDesignator) { MODEL.open(holdingDesignator); }

    public static void close() { MODEL.close(); }

    public static boolean cursorFree() { return MODEL.cursorFree(); }

    /** Returns the new cursor state (true = free). */
    public static boolean toggleCursor() { return MODEL.toggleCursor(); }

    /** True when Escape was consumed because the overlay was open. */
    public static boolean onEscape() { return MODEL.onEscape(); }

    public static void tick(MinecraftClient client, boolean holdingDesignator) {
        boolean alive = client.player != null && client.player.isAlive();
        MODEL.tick(holdingDesignator, alive);
    }
}
