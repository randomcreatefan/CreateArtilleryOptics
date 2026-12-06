package dev.CAOproject.artilleryoptics.recon.mc;

import java.util.List;

import dev.CAOproject.artilleryoptics.hud.ScopeMask;
import dev.CAOproject.artilleryoptics.util.CoordFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Landing-sphere readout, drawn top-left under the top bar. NOT compiled or tested through Loom yet.
 *
 * Detail is shown for the centremost probe (lower-middle when the count is even); one summary line per sphere follows.
 * Freshness is written as [LIVE] or [STALE], never colour alone. Unknown space is always reported next to the
 * counts, and a value that no block provided is shown as "--", never as zero.
 */
public final class ReconHud {
    private static final int GOLD = 0xFFFFD34F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int PANEL = 0x99000000;
    /** Gap kept between this panel and the see-through scope circle, in GUI pixels. */
    private static final int SCOPE_MARGIN = 6;
    private static final double MIN_SCALE = 0.55;

    private ReconHud() {}

    public static void draw(DrawContext ctx, MinecraftClient client) {
        List<ReconView.Sphere> spheres = ReconClient.view().spheres();
        if (spheres.isEmpty()) return;
        TextRenderer font = client.textRenderer;
        int latestSalvo = 0;
        for (ReconView.Sphere s : spheres) latestSalvo = Math.max(latestSalvo, s.salvoId());
        List<ReconView.Sphere> latest = new java.util.ArrayList<>();
        for (ReconView.Sphere s : spheres) if (s.salvoId() == latestSalvo) latest.add(s);
        ReconView.Sphere main = latest.get((latest.size() - 1) / 2);
        int lineHeight = font.fontHeight + 2;
        int x = 8;
        int y = 30;
        int maxLines = Math.max(6, (int) (ctx.getScaledWindowHeight() * 0.45 - y) / lineHeight);

        java.util.List<String[]> lines = new java.util.ArrayList<>(); // text, color name
        lines.add(new String[] {"RECON  " + spheres.size() + " SPHERES  R10", "gold"});
        lines.add(new String[] {String.format("PROBE %d  %s %ds  X %s Y %s Z %s", main.probeId(),
            main.live() ? "[LIVE]" : "[STALE]", main.ageSeconds(), CoordFormat.of(main.x()), CoordFormat.of(main.y()),
            CoordFormat.of(main.z())), "white"});
        lines.add(new String[] {"BLOCKS DETECTED", "gold"});
        int shown = Math.min(main.blockTypes().size(), 6);
        for (int i = 0; i < shown; i++) lines.add(new String[] {"  " + blockName(main.blockTypes().get(i)), "white"});
        if (main.blockTypes().size() > shown) lines.add(new String[] {"  +" + (main.blockTypes().size() - shown) + " more", "gray"});
        if (main.blockTypes().isEmpty()) lines.add(new String[] {"  none observed", "gray"});
        lines.add(new String[] {"MEDIAN HARDNESS: " + number(main.medianHardness()), "white"});
        lines.add(new String[] {"MEDIAN BLAST RESISTANCE: " + number(main.medianBlastResistance()), "white"});
        lines.add(new String[] {"CBC TOUGHNESS: " + number(main.medianCbcToughness()) + "  CBC HARDNESS: "
            + number(main.medianCbcHardness()), "white"});
        lines.add(new String[] {"SURFACE " + main.surfaceBlocks() + "  UNBREAKABLE " + main.unbreakableBlocks()
            + "  UNKNOWN " + main.unknownBlocks() + "/" + main.totalBlocks(), "gray"});
        for (ReconView.Sphere s : spheres) {
            lines.add(new String[] {String.format("P%d %s %ds  H %s  B %s", s.probeId(), s.live() ? "[LIVE]" : "[STALE]",
                s.ageSeconds(), number(s.medianHardness()), number(s.medianBlastResistance())), "gray"});
        }

        // Keep the panel and its text out of the see-through scope circle: shrink the text to fit the space left of it.
        int screenWidth = ctx.getScaledWindowWidth();
        int screenHeight = ctx.getScaledWindowHeight();
        double bottomLimit = screenHeight * 0.45;
        double clearRight = ScopeMask.clearRight(screenWidth / 2.0, screenHeight / 2.0, ScopeMask.radiusFor(screenHeight),
            y - 3, bottomLimit) - SCOPE_MARGIN;
        int widest = 0;
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) widest = Math.max(widest, font.getWidth(lines.get(i)[0]));
        double available = clearRight - (x - 4) - 8;
        double scale = widest > available ? Math.max(MIN_SCALE, available / widest) : 1.0;
        int scaledLineHeight = Math.max(7, (int) Math.round(lineHeight * scale));
        maxLines = Math.max(6, (int) (bottomLimit - y) / scaledLineHeight);
        int count = Math.min(lines.size(), maxLines);
        int width = 0;
        for (int i = 0; i < count; i++) width = Math.max(width, font.getWidth(lines.get(i)[0]));
        int panelWidth = (int) Math.ceil(width * scale);

        // If even the smallest text does not fit, the panel is cut off at the circle instead of drawn into it.
        ctx.enableScissor(0, 0, (int) Math.min(screenWidth, Math.max(0, Math.floor(clearRight))), screenHeight);
        ctx.fill(x - 4, y - 3, x + panelWidth + 4, y + count * scaledLineHeight, PANEL);
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) scale, (float) scale, 1.0F);
        for (int i = 0; i < count; i++) {
            String[] line = lines.get(i);
            int color = line[1].equals("gold") ? GOLD : line[1].equals("gray") ? GRAY : WHITE;
            ctx.drawText(font, line[0], Math.round(x / (float) scale), Math.round((y + i * scaledLineHeight) / (float) scale), color, false);
        }
        ctx.getMatrices().pop();
        ctx.disableScissor();
    }

    private static String number(float value) {
        return Float.isNaN(value) ? "--" : String.format("%.2f", value);
    }

    private static String blockName(String id) {
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) return id;
        return Registries.BLOCK.getOrEmpty(identifier).map(block -> block.getName().getString()).orElse(id);
    }
}
