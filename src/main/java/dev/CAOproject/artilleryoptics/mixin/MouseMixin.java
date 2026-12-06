package dev.CAOproject.artilleryoptics.mixin;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.SliceState;
import dev.CAOproject.artilleryoptics.client.ZoomState;
import dev.CAOproject.artilleryoptics.hud.OverlayLayout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the sight overlay is open and no screen is: scroll zooms, Ctrl+scroll moves the Y slice (neither changes the
 * hotbar), and with the cursor freed a left click on the X button closes the overlay while every other click is swallowed
 * instead of re-grabbing the mouse or attacking. Client only. NOT compiled or tested through Loom yet.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Shadow @Final private MinecraftClient client;

    @Shadow public abstract boolean isCursorLocked();

    @Shadow public abstract double getX();

    @Shadow public abstract double getY();

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void artilleryOptics$overlayScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (this.client.currentScreen != null || !OverlayState.isOpen() || vertical == 0.0) return;
        if (Screen.hasControlDown()) SliceState.scroll(vertical > 0.0 ? 1 : -1);
        else ZoomState.scroll(vertical);
        ci.cancel();
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void artilleryOptics$overlayClicks(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (this.client.currentScreen != null || !OverlayState.isOpen() || this.isCursorLocked()) return;
        if (action == GLFW.GLFW_PRESS && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            Window w = this.client.getWindow();
            double x = this.getX() * w.getScaledWidth() / w.getWidth();
            double y = this.getY() * w.getScaledHeight() / w.getHeight();
            if (OverlayLayout.hitsCloseButton(w.getScaledWidth(), x, y)) OverlayState.close();
        }
        ci.cancel();
    }
}
