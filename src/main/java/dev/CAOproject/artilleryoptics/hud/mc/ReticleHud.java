// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud.mc;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.Rangefinder;
import dev.CAOproject.artilleryoptics.client.ZoomState;
import dev.CAOproject.artilleryoptics.hud.MilScale;
import dev.CAOproject.artilleryoptics.hud.RangeReadout;
import dev.CAOproject.artilleryoptics.hud.ScopeMask;
import dev.CAOproject.artilleryoptics.hud.ZoomModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * The scope view. While the overlay is open everything outside a circle around the screen centre is blacked out (the world
 * shows only inside the reticle, like a gun sight), and the circle carries a gold ring, a cross with mil dots and the
 * distance readout. The mask, ring, arms and dots are drawn at real screen resolution (the GUI matrix is scaled back by the
 * GUI scale factor), so the circle is smooth at any GUI scale. NOT compiled or tested through Loom yet; the geometry and
 * the mil arithmetic (ScopeMask, MilScale, RangeReadout, ZoomModel) are unit-tested.
 */
public final class ReticleHud {
    private static final int BLACK = 0xFF000000;
    private static final int RING = 0xFFE8B93C;
    private static final int DOT = 0xFFFFD34F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int MARGIN_REAL = 6;

    private ReticleHud() {}

    private static boolean active(MinecraftClient client) {
        return client.currentScreen == null && OverlayState.isOpen();
    }

    /** Blacks out everything outside the scope circle. Drawn first, so every other overlay element sits on top of it. */
    public static void drawMask(DrawContext ctx, MinecraftClient client) {
        if (!active(client)) return;
        double scale = client.getWindow().getScaleFactor();
        int realWidth = (int) Math.ceil(ctx.getScaledWindowWidth() * scale);
        int realHeight = (int) Math.ceil(ctx.getScaledWindowHeight() * scale);
        double cx = realWidth / 2.0;
        double cy = realHeight / 2.0;
        double radius = ScopeMask.radiusFor(realHeight);
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1.0 / scale), (float) (1.0 / scale), 1.0F);
        for (int row = 0; row < realHeight; row++) {
            int[] hole = ScopeMask.hole(row, cx, cy, radius, realWidth);
            if (hole == null) {
                ctx.fill(0, row, realWidth, row + 1, BLACK);
                continue;
            }
            if (hole[0] > 0) ctx.fill(0, row, hole[0], row + 1, BLACK);
            if (hole[1] < realWidth) ctx.fill(hole[1], row, realWidth, row + 1, BLACK);
        }
        ctx.getMatrices().pop();
    }

    /** The ring, cross, mil dots and distance readout. */
    public static void draw(DrawContext ctx, MinecraftClient client) {
        if (!active(client)) return;
        double scale = client.getWindow().getScaleFactor();
        int scaledWidth = ctx.getScaledWindowWidth();
        int scaledHeight = ctx.getScaledWindowHeight();
        int realWidth = (int) Math.ceil(scaledWidth * scale);
        int realHeight = (int) Math.ceil(scaledHeight * scale);
        int cx = realWidth / 2;
        int cy = realHeight / 2;
        double radius = ScopeMask.radiusFor(realHeight);

        double fov = ZoomModel.effectiveFov(client.options.getFov().getValue(), ZoomState.magnification());
        double ppm = MilScale.pixelsPerMil(fov, realHeight);
        if (ppm <= 0.0) return;
        int spacing = MilScale.spacingMils(ppm, 6.0 * scale);
        int[] dots = MilScale.dotOffsets(spacing, ppm, radius - MARGIN_REAL * scale);
        int thickness = Math.max(2, (int) Math.round(scale / 2.0));
        int gap = (int) Math.round(2.0 * scale);

        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1.0 / scale), (float) (1.0 / scale), 1.0F);
        int steps = Math.max(64, (int) Math.round(2.0 * Math.PI * radius));
        for (int i = 0; i < steps; i++) {
            double a = 2.0 * Math.PI * i / steps;
            int x = cx + (int) Math.round((radius - thickness) * Math.cos(a));
            int y = cy + (int) Math.round((radius - thickness) * Math.sin(a));
            ctx.fill(x, y, x + thickness, y + thickness, RING);
        }
        int half = thickness / 2;
        int reach = (int) Math.round(radius - thickness);
        ctx.fill(cx - reach, cy - half, cx - gap, cy - half + thickness, RING);
        ctx.fill(cx + gap, cy - half, cx + reach, cy - half + thickness, RING);
        ctx.fill(cx - half, cy - reach, cx - half + thickness, cy - gap, RING);
        ctx.fill(cx - half, cy + gap, cx - half + thickness, cy + reach, RING);
        for (int i = 0; i < dots.length; i++) {
            int offset = dots[i];
            int size = (i + 1) % 5 == 0 ? thickness * 3 : thickness * 2; // every fifth dot is larger
            int h = size / 2;
            ctx.fill(cx - offset - h, cy - h, cx - offset + size - h, cy + size - h, DOT);
            ctx.fill(cx + offset - h, cy - h, cx + offset + size - h, cy + size - h, DOT);
            ctx.fill(cx - h, cy - offset - h, cx + size - h, cy - offset + size - h, DOT);
            ctx.fill(cx - h, cy + offset - h, cx + size - h, cy + offset + size - h, DOT);
        }
        ctx.getMatrices().pop();

        // Readouts inside the circle, on small opaque strips (scaled GUI coordinates).
        TextRenderer font = client.textRenderer;
        double scaledRadius = radius / scale;
        int scx = scaledWidth / 2;
        int scy = scaledHeight / 2;
        double distance = Rangefinder.distance();
        strip(ctx, font, "DIST " + RangeReadout.format(distance), scx, (int) (scy - scaledRadius + 10),
            RangeReadout.known(distance) ? WHITE : GRAY);
        strip(ctx, font, "DOT " + spacing + " MIL", scx, (int) (scy + scaledRadius - 10 - font.fontHeight), GRAY);
    }

    private static void strip(DrawContext ctx, TextRenderer font, String text, int centreX, int y, int color) {
        int w = font.getWidth(text);
        ctx.fill(centreX - w / 2 - 3, y - 3, centreX + w / 2 + 3, y + font.fontHeight + 2, PanelStyle.BORDER);
        ctx.fill(centreX - w / 2 - 2, y - 2, centreX + w / 2 + 2, y + font.fontHeight + 1, PanelStyle.BACKGROUND);
        ctx.drawText(font, text, centreX - w / 2, y, color, false);
    }
}
