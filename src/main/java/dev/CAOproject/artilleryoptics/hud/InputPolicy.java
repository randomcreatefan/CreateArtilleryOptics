package dev.CAOproject.artilleryoptics.hud;

import java.util.Set;

/**
 * Which key bindings keep working while the sight overlay is open. Walking (WASD) and jump, the screenshot key (F2),
 * and the mod's own bindings pass through; every other binding is taken by the overlay. F1, F3 and F4 are not key bindings
 * (Minecraft reads them directly), so they are never affected. Decided by translation key, so it is testable without Minecraft.
 */
public final class InputPolicy {
    private static final Set<String> PASS_THROUGH = Set.of(
        "key.forward", "key.back", "key.left", "key.right", "key.jump", "key.screenshot");

    private InputPolicy() {}

    public static boolean passesThrough(String translationKey) {
        return PASS_THROUGH.contains(translationKey) || translationKey.startsWith("key.artillery_optics.");
    }
}
