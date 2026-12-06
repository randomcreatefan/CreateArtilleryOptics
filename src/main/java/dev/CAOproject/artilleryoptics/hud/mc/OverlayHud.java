package dev.CAOproject.artilleryoptics.hud.mc;

import dev.CAOproject.artilleryoptics.client.OverlayInput;
import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.SightClient;
import dev.CAOproject.artilleryoptics.client.ZoomState;
import dev.CAOproject.artilleryoptics.hud.OverlayLayout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** The overlay's own controls: the X button (top right) and a one-line key hint above the hotbar. NOT compiled or tested through Loom yet. */
public final class OverlayHud {
    private static final int BUTTON = 0xAA5A1010;
    private static final int BUTTON_HOVER = 0xFFB02020;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;

    private OverlayHud() {}

    public static void draw(DrawContext ctx, MinecraftClient client) {
        if (client.currentScreen != null || !OverlayState.isOpen()) return;
        TextRenderer font = client.textRenderer;
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();

        int[] b = OverlayLayout.closeButton(width);
        boolean hover = false;
        if (OverlayState.cursorFree()) {
            double mx = client.mouse.getX() * width / client.getWindow().getWidth();
            double my = client.mouse.getY() * height / client.getWindow().getHeight();
            hover = OverlayLayout.hitsCloseButton(width, mx, my);
        }
        ctx.fill(b[0], b[1], b[2], b[3], hover ? BUTTON_HOVER : BUTTON);
        ctx.drawText(font, "X", b[0] + (OverlayLayout.CLOSE_SIZE - font.getWidth("X")) / 2,
            b[1] + (OverlayLayout.CLOSE_SIZE - font.fontHeight) / 2 + 1, WHITE, true);

        String cursor = OverlayInput.cursorKey() == null ? "?" : OverlayInput.cursorKey().getBoundKeyLocalizedText().getString();
        String launch = SightClient.probeKey() == null ? "?" : SightClient.probeKey().getBoundKeyLocalizedText().getString();
        String hint = String.format("SCROLL: ZOOM %dX  |  CTRL+SCROLL: SLICE  |  %s: CURSOR%s  |  %s: LAUNCH  |  ESC / X: CLOSE",
            ZoomState.magnification(), cursor, OverlayState.cursorFree() ? " (FREE)" : "", launch);
        int hintWidth = (int) (font.getWidth(hint) * 0.7F) + 8;
        int hx = width / 2 - hintWidth / 2;
        ctx.fill(hx - 1, 16, hx + hintWidth + 1, 28, PanelStyle.BORDER);
        ctx.fill(hx, 17, hx + hintWidth, 27, PanelStyle.BACKGROUND);
        PanelStyle.small(ctx, font, hint, hx + 4, 20, GRAY);
    }
}
