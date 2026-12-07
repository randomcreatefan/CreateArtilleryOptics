// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud.mc;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Look shared by the overlay's panels: an opaque dark body with a 1 px border, a header band for the title and a
 * footer band for a caption. Opaque on purpose: nothing from the world shows through the overlay's instruments.
 * NOT compiled or tested through Loom yet.
 */
public final class PanelStyle {
    public static final int BACKGROUND = 0xFF0D1117;
    public static final int BORDER = 0xFF3A4350;
    public static final int BAND = 0xFF161C24;
    public static final int HEADER_HEIGHT = 10;
    public static final int FOOTER_HEIGHT = 9;

    private PanelStyle() {}

    /** Draws the body, border, header band with {@code title} and footer band with {@code footer} (either may be null). */
    public static void draw(DrawContext ctx, TextRenderer font, int x, int y, int w, int h,
                            String title, int titleColor, String footer, int footerColor) {
        ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER);
        ctx.fill(x, y, x + w, y + h, BACKGROUND);
        ctx.fill(x, y, x + w, y + HEADER_HEIGHT, BAND);
        ctx.fill(x, y + h - FOOTER_HEIGHT, x + w, y + h, BAND);
        if (title != null) clipped(ctx, font, title, x + 3, y + 2, w - 4, titleColor);
        if (footer != null) clipped(ctx, font, footer, x + 3, y + h - FOOTER_HEIGHT + 2, w - 4, footerColor);
    }

    /** Text at 70% size, cut off at {@code maxWidth} pixels instead of spilling over the panel's edge. */
    public static void clipped(DrawContext ctx, TextRenderer font, String text, int x, int y, int maxWidth, int color) {
        ctx.enableScissor(x, y - 1, x + maxWidth, y + 8);
        small(ctx, font, text, x, y, color);
        ctx.disableScissor();
    }

    public static void small(DrawContext ctx, TextRenderer font, String text, int x, int y, int color) {
        float scale = 0.7F;
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1.0F);
        ctx.drawText(font, text, Math.round(x / scale), Math.round(y / scale), color, false);
        ctx.getMatrices().pop();
    }
}
