// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.bands.RangeBand;
import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.SightClient;
import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.hud.DialGeometry;
import dev.CAOproject.artilleryoptics.hud.ElevationScale;
import dev.CAOproject.artilleryoptics.hud.mc.OverlayHud;
import dev.CAOproject.artilleryoptics.hud.mc.RadarHud;
import dev.CAOproject.artilleryoptics.hud.mc.ReticleHud;
import dev.CAOproject.artilleryoptics.hud.mc.SliceHud;
import dev.CAOproject.artilleryoptics.hud.mc.TargetHud;
import dev.CAOproject.artilleryoptics.recon.mc.ReconHud; // M3-HOOK
import dev.CAOproject.artilleryoptics.sight.ProbeResults;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import dev.CAOproject.artilleryoptics.sight.SightState;
import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Sight HUD. It is drawn only while a sight item is held, and every number on it is computed by the server:
 * bore elevation (the cannon's barrel, read from the assembled contraption), compass bearing, the loaded
 * projectile and charge, and a per-projectile level-ground range scale. Camera pitch is shown separately and
 * labeled as a diagnostic, because it is not the cannon's elevation.
 */
public final class ArtilleryOpticsHud {
    private static final int GOLD = 0xFFFFD34F;
    private static final int GOLD_DIM = 0x99FFD34F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int RED = 0xFFFF5555;
    private static final int GREEN = 0xFF7CFC7C;
    private static final int PANEL = 0x99000000;

    private static final String VERSION = FabricLoader.getInstance().getModContainer(ArtilleryOptics.MOD_ID)
        .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("?");

    private ArtilleryOpticsHud() {}

    public static void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || SightLink.held(client.player) == null) return;
        SightState state = SightClient.state();
        boolean overlay = OverlayState.isOpen();
        // Scope view: black out everything outside the reticle circle first, so all the rest is drawn on top of it.
        if (overlay) ReticleHud.drawMask(ctx, client);
        drawTopBar(ctx, client, state);
        // With the overlay closed only the top bar is shown.
        if (!overlay) return;
        ReticleHud.draw(ctx, client);
        RadarHud.draw(ctx, client);
        SliceHud.draw(ctx, client);
        TargetHud.draw(ctx, client);
        OverlayHud.draw(ctx, client);
        ReconHud.draw(ctx, client); // M3-HOOK
        if (state != null && state.hasBore()) drawDial(ctx, client, state);
    }

    // ------------------------------------------------------------------ top bar

    private record Line(String text, int color) {}

    private static final int AMBER = 0xFFFFAA00;

    /**
     * One-line bar with the information the old multi-line panel carried. Segments are listed in priority order and
     * any that do not fit the window width are dropped, so the bar degrades instead of overflowing. Every state is
     * readable without colour (numbers and words carry the meaning).
     */
    private static void drawTopBar(DrawContext ctx, MinecraftClient client, SightState s) {
        TextRenderer font = client.textRenderer;
        int width = ctx.getScaledWindowWidth();
        DesignatorTier[] tiers = DesignatorTier.values();
        DesignatorTier tier = s == null ? DesignatorTier.MK_I : tiers[Math.max(0, Math.min(s.tier(), tiers.length - 1))];

        List<Line> segments = new ArrayList<>();
        segments.add(new Line("DESIGNATOR " + tier.displayName(), GOLD));
        if (s == null) {
            segments.add(new Line("WAITING FOR SERVER...", GRAY));
        } else if (!s.hasBore()) {
            segments.add(new Line(s.message(), RED));
        } else {
            segments.add(new Line(String.format("BORE %+.1f\u00B0", ElevationScale.display(s.boreElevationDegrees())), WHITE));
            segments.add(probesSegment(s));
            if (s.hasLoad() && s.overloaded()) segments.add(new Line("! OVERLOAD", RED));
            if (s.hasLoad()) {
                segments.add(new Line(String.format("REF CHG %.2f", s.launchSpeed()), WHITE));
                // Shown only when the charge limits the bands: the planner never plans past what the loaded cannon can reach.
                if (s.reachBlocks() > 0 && s.reachBlocks() < 599.5F) segments.add(new Line("REACH " + formatRange(s.reachBlocks()), AMBER));
                segments.add(new Line("LVL RNG " + (s.levelRangeAtBore() > 0 ? formatRange(s.levelRangeAtBore()) : "--"), WHITE));
                segments.add(new Line(String.format("SPR +/-%.1f\u00B0", s.maxScatterDegrees()), WHITE));
                segments.add(new Line(Text.translatable(s.projectileKey()).getString(), WHITE));
            } else {
                segments.add(new Line(s.message(), AMBER));
            }
            segments.add(new Line(String.format("BRG %05.1f\u00B0", s.boreBearingDegrees()), WHITE));
        }
        // Diagnostic only: the player's view angle, which is NOT the cannon's elevation.
        segments.add(new Line(String.format("CAM %+.1f\u00B0", -client.gameRenderer.getCamera().getPitch()), GRAY));

        int available = width - 24;
        int separator = font.getWidth(" | ");
        List<Line> shown = new ArrayList<>();
        int used = 0;
        for (Line line : segments) {
            int w = font.getWidth(line.text()) + (shown.isEmpty() ? 0 : separator);
            if (used + w <= available) {
                shown.add(line);
                used += w;
            }
        }
        int x = (width - used) / 2;
        ctx.fill(x - 4, 3, x + used + 4, 15, PANEL);
        int cursor = x;
        for (int i = 0; i < shown.size(); i++) {
            if (i > 0) {
                ctx.drawText(font, " | ", cursor, 5, GRAY, false);
                cursor += separator;
            }
            ctx.drawText(font, shown.get(i).text(), cursor, 5, shown.get(i).color(), false);
            cursor += font.getWidth(shown.get(i).text());
        }
    }

    private static Line probesSegment(SightState s) {
        String key = SightClient.probeKey() == null ? "?" : SightClient.probeKey().getBoundKeyLocalizedText().getString();
        StringBuilder text = new StringBuilder("PROBES " + s.magazineProbes() + "/" + s.magazineCapacity());
        if (s.magazineProbes() < s.magazineCapacity()) {
            text.append(String.format(" +1 in %.1fs", s.ticksToNextProbe() / 20.0));
        }
        if (s.activeProbes() > 0) text.append(" FLYING ").append(s.activeProbes());
        if (s.magazineProbes() > 0) text.append(" [").append(key).append("]");
        return new Line(text.toString(), s.magazineProbes() > 0 ? GREEN : AMBER);
    }

    private static String formatRange(double blocks) {
        return blocks >= 1000.0 ? String.format("%.2fk", blocks / 1000.0) : String.format("%.0f", blocks);
    }

    // ------------------------------------------------------------------ dial

    /**
     * Quarter dial, 0 degrees pointing left along the horizontal and 90 degrees straight up, anchored at the
     * lower right. Outer labels are elevation; inner small labels are the level-ground range for that elevation
     * with the currently loaded projectile and charge (not a universal table).
     */
    private static void drawDial(DrawContext ctx, MinecraftClient client, SightState s) {
        TextRenderer font = client.textRenderer;
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        double radius = Math.min(110.0, height / 3.0);
        double ox = width - 24.0;
        double oy = height - 34.0;

        // Translucent backing so labels stay readable over bright terrain. It covers the gauge's own 0..60 degree sector
        // only: a full quarter disc would overshoot the 60 degree line.
        double backing = radius + 2;
        for (int row = (int) (oy - backing); row <= (int) oy + 1; row++) {
            double[] span = DialGeometry.rowSpan(Math.max(0.0, oy - row), backing, ElevationScale.MAX_DEGREES);
            if (span == null) continue;
            ctx.fill((int) Math.floor(ox - span[1]), row, (int) Math.ceil(ox - span[0]) + 1, row + 1, 0x66000000);
        }

        // Reference lines and arc.
        line(ctx, ox, oy, ox - radius, oy, GOLD_DIM, 1);
        // The dial ends at the cannon's mechanical limit: nothing above +60 degrees is drawn.
        line(ctx, ox, oy, ox - radius * Math.cos(Math.toRadians(ElevationScale.MAX_DEGREES)),
            oy - radius * Math.sin(Math.toRadians(ElevationScale.MAX_DEGREES)), GOLD_DIM, 1);
        for (double deg = 0; deg <= ElevationScale.MAX_DEGREES; deg += 0.5) {
            double r = Math.toRadians(deg);
            int px = (int) Math.round(ox - radius * Math.cos(r));
            int py = (int) Math.round(oy - radius * Math.sin(r));
            ctx.fill(px, py, px + 1, py + 1, GOLD);
        }

        // Ticks, elevation labels and range labels.
        for (int deg = 0; deg <= (int) ElevationScale.MAX_DEGREES; deg += 5) {
            double r = Math.toRadians(deg);
            double cos = Math.cos(r);
            double sin = Math.sin(r);
            boolean major = deg % 10 == 0;
            double tick = major ? 8.0 : 4.0;
            line(ctx, ox - radius * cos, oy - radius * sin, ox - (radius - tick) * cos, oy - (radius - tick) * sin, GOLD, 1);
            if (!major) continue;
            String label = Integer.toString(deg);
            double lx = ox - (radius + 11.0) * cos;
            double ly = oy - (radius + 11.0) * sin;
            ctx.drawText(font, label, (int) Math.round(lx - font.getWidth(label) / 2.0), (int) Math.round(ly - 4),
                WHITE, true);

            int index = (deg - SightState.RANGE_FIRST_DEGREES) / SightState.RANGE_STEP_DEGREES;
            if (s.hasLoad() && deg >= SightState.RANGE_FIRST_DEGREES && deg < 90 && index >= 0
                && index < s.rangeTable().length && s.rangeTable()[index] > 0) {
                String range = formatRange(s.rangeTable()[index]);
                float scale = 0.7F;
                double inner = radius - ((deg / 10) % 2 == 0 ? 17.0 : 29.0); // alternate radius so neighbours never collide
                double rx = ox - inner * cos;
                double ry = oy - inner * sin;
                ctx.getMatrices().push();
                ctx.getMatrices().scale(scale, scale, 1.0F);
                ctx.drawText(font, range, (int) Math.round((rx - font.getWidth(range) * scale / 2.0) / scale),
                    (int) Math.round((ry - 3.0) / scale), 0xFFE0E0E0, false);
                ctx.getMatrices().pop();
            }
        }

        // Needle at the cannon's bore elevation, clamped to the dial: it can never point above +60 degrees.
        double raw = s.boreElevationDegrees();
        double nr = Math.toRadians(ElevationScale.pointer(raw));
        boolean outside = raw < 0.0 || ElevationScale.beyondLimit(raw);
        int needle = outside ? RED : GREEN;
        line(ctx, ox, oy, ox - (radius + 4.0) * Math.cos(nr), oy - (radius + 4.0) * Math.sin(nr), needle, 2);
        ctx.fill((int) ox - 2, (int) oy - 2, (int) ox + 3, (int) oy + 3, needle);

        String value = String.format("%+.1f\u00B0", ElevationScale.display(raw)) + (ElevationScale.beyondLimit(raw) ? " LIMIT" : "");
        ctx.drawText(font, value, (int) (ox - font.getWidth(value)), (int) (oy + 6), needle, true);
    }

    // ------------------------------------------------------------------ probe results

    public static final int[] PROBE_COLORS = {0xFFFF6B6B, 0xFFFFB86B, 0xFFFFE66B, 0xFF6BFFB0, 0xFF6BB8FF};

    /**
     * Side view of the last salvo along its own firing line: x = horizontal distance from the muzzle, y = height
     * relative to the muzzle. Trajectories are the probes' simulated flights; light columns are terrain surfaces the
     * probes actually observed (gaps are unknown, not clear). A trajectory ending in HIT is where the probe stopped;
     * that is a prediction of the mean shot, not a guaranteed impact, because real shells scatter.
     */
    private static void drawProfile(DrawContext ctx, MinecraftClient client, ProbeResults r) {
        if (!r.present() || r.probes().isEmpty()) return;
        TextRenderer font = client.textRenderer;
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();

        int gw = Math.min(180, width / 3);
        int gh = 56;
        int gx = 8;
        int gy = height - 34 - gh;
        java.util.TreeMap<Integer, List<ProbeResults.ProbePath>> byBand = new java.util.TreeMap<>();
        for (ProbeResults.ProbePath path : r.probes()) byBand.computeIfAbsent(path.band(), k -> new ArrayList<>()).add(path);
        int legendLines = byBand.size();
        int topY = gy - (legendLines * 7 + 12);
        ctx.fill(gx - 3, topY - 3, gx + gw + 3, gy + gh + 3, PANEL);
        small(ctx, font, "PROBE RESULTS  SALVO #" + r.salvoId() + "  (side view)", gx, topY, GOLD);

        double maxDist = 100.0;
        double relMin = 0.0;
        double relMax = 0.0;
        for (ProbeResults.ProbePath path : r.probes()) {
            for (int i = 0; i < path.dist().length; i++) {
                maxDist = Math.max(maxDist, path.dist()[i]);
                relMin = Math.min(relMin, path.rel()[i]);
                relMax = Math.max(relMax, path.rel()[i]);
            }
        }
        for (int i = 0; i < r.terrainTop().length; i++) {
            float top = r.terrainTop()[i];
            if (Float.isNaN(top)) continue;
            maxDist = Math.max(maxDist, (i + 1.0) * r.terrainBinBlocks());
            relMin = Math.min(relMin, top);
            relMax = Math.max(relMax, top);
        }
        maxDist = Math.ceil(maxDist / 50.0) * 50.0;
        double pad = Math.max(5.0, (relMax - relMin) * 0.08);
        relMax += pad;
        relMin -= pad;
        double sx = (gw - 2) / maxDist;
        double sy = (gh - 2) / (relMax - relMin);

        ctx.fill(gx, gy, gx + gw, gy + gh, 0x55000000);

        // Observed terrain columns, then the muzzle-altitude baseline.
        for (int i = 0; i < r.terrainTop().length; i++) {
            float top = r.terrainTop()[i];
            if (Float.isNaN(top)) continue;
            int x0 = gx + 1 + (int) Math.floor(i * r.terrainBinBlocks() * sx);
            int x1 = gx + 1 + (int) Math.floor((i + 1) * r.terrainBinBlocks() * sx);
            int y = gy + gh - 1 - (int) Math.round((top - relMin) * sy);
            ctx.fill(x0, y, Math.max(x1, x0 + 1), gy + gh - 1, 0xAA9CC3E6);
        }
        int baseY = gy + gh - 1 - (int) Math.round((0.0 - relMin) * sy);
        ctx.fill(gx + 1, baseY, gx + gw - 1, baseY + 1, 0x66FFFFFF);

        for (int p = 0; p < r.probes().size(); p++) {
            ProbeResults.ProbePath path = r.probes().get(p);
            int color = PROBE_COLORS[(path.band() >= 0 ? path.band() : p) % PROBE_COLORS.length];
            double prevX = 0;
            double prevY = 0;
            for (int i = 0; i < path.dist().length; i++) {
                double px = gx + 1 + path.dist()[i] * sx;
                double py = gy + gh - 1 - (path.rel()[i] - relMin) * sy;
                if (i > 0) line(ctx, prevX, prevY, px, py, color, 1);
                prevX = px;
                prevY = py;
            }
            if (path.dist().length > 0) {
                int ex = (int) Math.round(prevX);
                int ey = (int) Math.round(prevY);
                if (path.status() == ProbeFlight.Status.IMPACTED) {
                    ctx.fill(ex - 1, ey - 1, ex + 2, ey + 2, color);
                } else if (path.status() == ProbeFlight.Status.ACTIVE) {
                    ctx.fill(ex - 1, ey - 1, ex + 1, ey + 1, WHITE);
                } else {
                    ctx.fill(ex - 1, ey - 1, ex + 2, ey, color);
                    ctx.fill(ex - 1, ey + 1, ex + 2, ey + 2, color);
                }
            }
        }

        int row = 0;
        for (java.util.Map.Entry<Integer, List<ProbeResults.ProbePath>> entry : byBand.entrySet()) {
            int bandIndex = entry.getKey();
            String label = bandIndex >= 0 ? RangeBand.of(bandIndex).label() : "FAN";
            int color = PROBE_COLORS[(bandIndex >= 0 ? bandIndex : 0) % PROBE_COLORS.length];
            small(ctx, font, label + " x" + entry.getValue().size() + "  " + bandSummary(entry.getValue()),
                gx, topY + 9 + row * 7, color);
            row++;
        }

        small(ctx, font, String.format("%+.0f", relMax), gx + 2, gy + 1, GRAY);
        small(ctx, font, String.format("%+.0f", relMin), gx + 2, gy + gh - 8, GRAY);
        String far = (int) maxDist + " blocks";
        small(ctx, font, far, gx + gw - (int) (font.getWidth(far) * 0.7) - 2, gy + gh - 8, GRAY);
    }

    public static String bandSummary(List<ProbeResults.ProbePath> paths) {
        int hits = 0;
        int flying = 0;
        int stopped = 0;
        float minHit = Float.MAX_VALUE;
        float maxHit = 0;
        for (ProbeResults.ProbePath path : paths) {
            float end = path.dist().length == 0 ? 0 : path.dist()[path.dist().length - 1];
            if (path.status() == ProbeFlight.Status.IMPACTED) {
                hits++;
                minHit = Math.min(minHit, end);
                maxHit = Math.max(maxHit, end);
            } else if (path.status() == ProbeFlight.Status.ACTIVE) {
                flying++;
            } else {
                stopped++;
            }
        }
        StringBuilder text = new StringBuilder();
        if (hits > 0) text.append(String.format("HIT %d (%.0f-%.0f)", hits, minHit, maxHit));
        if (flying > 0) text.append(text.length() > 0 ? "  " : "").append("FLYING ").append(flying);
        if (stopped > 0) text.append(text.length() > 0 ? "  " : "").append("STOPPED ").append(stopped);
        return text.toString();
    }

    private static String statusText(ProbeFlight.Status status, float endDist) {
        return switch (status) {
            case ACTIVE -> "FLYING";
            case IMPACTED -> String.format("HIT at %.0f", endDist);
            case UNLOADED_BOUNDARY -> String.format("UNLOADED at %.0f", endDist);
            default -> String.format("STOPPED (limit) at %.0f", endDist);
        };
    }

    private static void small(DrawContext ctx, TextRenderer font, String text, int x, int y, int color) {
        float scale = 0.7F;
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1.0F);
        ctx.drawText(font, text, Math.round(x / scale), Math.round(y / scale), color, false);
        ctx.getMatrices().pop();
    }

    private static void line(DrawContext ctx, double x0, double y0, double x1, double y1, int color, int thickness) {
        int steps = (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0 : (double) i / steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t);
            ctx.fill(x, y, x + thickness, y + thickness, color);
        }
    }
}
