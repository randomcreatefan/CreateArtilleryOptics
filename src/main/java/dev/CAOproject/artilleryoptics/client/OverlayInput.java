package dev.CAOproject.artilleryoptics.client;

import dev.CAOproject.artilleryoptics.hud.InputPolicy;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Input takeover while the sight overlay is open. At the start of every client tick, before Minecraft reads its key
 * bindings, every binding that {@link InputPolicy} does not let through is drained and released, so nothing but
 * walking, jump, the screenshot key and this mod's own keys does anything. The cursor toggle (default Left Alt,
 * rebindable) frees or re-grabs the mouse; closing the overlay always re-grabs it and resets the zoom. NOT compiled or
 * tested through Loom yet; the rules it applies (InputPolicy, OverlayModel) are unit-tested.
 */
public final class OverlayInput {
    private static KeyBinding cursorKey;
    private static boolean wasOpen;

    private OverlayInput() {}

    public static KeyBinding cursorKey() { return cursorKey; }

    public static void init() {
        cursorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.artillery_optics.cursor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "category.artillery_optics"));
        ClientTickEvents.START_CLIENT_TICK.register(OverlayInput::startTick);
    }

    private static void startTick(MinecraftClient client) {
        // The toggle is always drained so presses made while the overlay is closed do not pile up.
        while (cursorKey.wasPressed()) {
            if (OverlayState.isOpen() && client.currentScreen == null) {
                if (OverlayState.toggleCursor()) client.mouse.unlockCursor();
                else client.mouse.lockCursor();
            }
        }

        boolean open = OverlayState.isOpen();
        if (open && client.currentScreen == null) {
            for (KeyBinding binding : client.options.allKeys) {
                if (InputPolicy.passesThrough(binding.getTranslationKey())) continue;
                while (binding.wasPressed()) { /* drained: the overlay owns this key */ }
                binding.setPressed(false);
            }
        }

        if (wasOpen && !open) {
            ZoomState.reset();
            if (client.currentScreen == null && !client.mouse.isCursorLocked()) client.mouse.lockCursor();
        }
        wasOpen = open;
    }
}
