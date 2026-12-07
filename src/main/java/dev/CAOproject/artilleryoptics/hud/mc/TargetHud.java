// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud.mc;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.SightClient;
import dev.CAOproject.artilleryoptics.client.TargetState;
import dev.CAOproject.artilleryoptics.hud.ScopeMask;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Target panel of the overlay, at the bottom centre under the scope circle (the vanilla hotbar is hidden while the overlay is open).
 * It is as wide as the circle, so it never reaches the slice panel on the left. Shows the last solved target (DIST, BRG, DY, LOW and HIGH
 * elevation with flight time and scatter); the header carries the id, the key and the word ESTIMATED. Every line comes from the server.
 * NOT compiled or tested through Loom yet; the wording is SolutionFormat.compact, which is unit-tested.
 */
public final class TargetHud {
    private static final int GOLD = 0xFFFFD34F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int AMBER = 0xFFFFAA00;

    private TargetHud() {}

    public static void draw(DrawContext ctx, MinecraftClient client) {
        if (client.currentScreen != null || !OverlayState.isOpen()) return;
        TextRenderer font = client.textRenderer;
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        TargetState.Target target = TargetState.get();
        List<String> lines = new ArrayList<>();
        boolean estimated = false;
        if (target == null) {
            lines.add("NO TARGET");
            lines.add("AIM, THEN PRESS THE KEY");
        } else for (String line : target.lines()) {
            if (line.equals("ESTIMATED")) estimated = true; else lines.add(line);
        }
        int panelWidth = Math.max(150, (int) (2 * ScopeMask.radiusFor(height)));
        panelWidth = Math.min(panelWidth, width - 16);
        int panelHeight = PanelStyle.HEADER_HEIGHT + 3 + lines.size() * 8 + 1;
        int x0 = (width - panelWidth) / 2;
        int top = height - panelHeight - 6;
        String key = SightClient.targetKey() == null ? "?" : SightClient.targetKey().getBoundKeyLocalizedText().getString();
        String title = target == null ? "TARGET  [" + key + "]" : "TARGET " + target.id() + (estimated ? "  ESTIMATED" : "") + "  [" + key + "]";
        PanelStyle.draw(ctx, font, x0, top, panelWidth, panelHeight, title, GOLD, null, GRAY);
        int y = top + PanelStyle.HEADER_HEIGHT + 3;
        for (String line : lines) {
            PanelStyle.clipped(ctx, font, line, x0 + 3, y, panelWidth - 4, target == null ? GRAY : line.startsWith("HIGH NONE") ? AMBER : WHITE);
            y += 8;
        }
    }
}
