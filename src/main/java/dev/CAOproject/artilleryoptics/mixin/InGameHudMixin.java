// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.mixin;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the vanilla hotbar (its item icons draw above the scope mask) while the sight overlay is open, so the bottom of the screen is
 * free for the target panel. {@code require = 0}: if the method is not found the mixin does nothing instead of stopping the game.
 * Client only. NOT compiled or tested through Loom yet.
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true, require = 0)
    private void artilleryOptics$hideHotbar(float tickDelta, DrawContext context, CallbackInfo ci) {
        if (OverlayState.isOpen()) ci.cancel();
    }
}
