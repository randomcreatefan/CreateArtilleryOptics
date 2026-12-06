package dev.CAOproject.artilleryoptics.mixin;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Escape closes the sight overlay instead of opening the pause menu. Only acts while no screen is open and the overlay
 * is open; every other key press is untouched. Client only. NOT compiled or tested through Loom yet.
 */
@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void artilleryOptics$closeOverlayOnEscape(long window, int key, int scancode, int action, int modifiers,
                                                      CallbackInfo ci) {
        if (key == GLFW.GLFW_KEY_ESCAPE && action == GLFW.GLFW_PRESS && this.client.currentScreen == null
            && OverlayState.onEscape()) {
            ci.cancel();
        }
    }
}
