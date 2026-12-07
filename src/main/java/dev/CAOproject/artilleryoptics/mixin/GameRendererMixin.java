// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.mixin;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.ZoomState;
import dev.CAOproject.artilleryoptics.hud.ZoomModel;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Narrows the world's field of view by the overlay's zoom while it is open. Only the world projection is changed
 * (changingFov is true there); the held-item projection keeps its normal field of view. Client only. NOT compiled or
 * tested through Loom yet.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void artilleryOptics$zoom(Camera camera, float tickDelta, boolean changingFov,
                                      CallbackInfoReturnable<Double> cir) {
        if (changingFov && OverlayState.isOpen()) {
            cir.setReturnValue(ZoomModel.effectiveFov(cir.getReturnValue(), ZoomState.magnification()));
        }
    }
}
