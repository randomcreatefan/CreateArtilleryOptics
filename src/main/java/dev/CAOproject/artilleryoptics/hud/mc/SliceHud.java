// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import dev.CAOproject.artilleryoptics.ArtilleryOpticsHud;
import dev.CAOproject.artilleryoptics.bands.RangeBand;
import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.client.SightClient;
import dev.CAOproject.artilleryoptics.client.SliceState;
import dev.CAOproject.artilleryoptics.hud.ScopeMask;
import dev.CAOproject.artilleryoptics.hud.SliceGeometry;
import dev.CAOproject.artilleryoptics.hud.SliceModel;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import dev.CAOproject.artilleryoptics.recon.TerrainMap;
import dev.CAOproject.artilleryoptics.recon.mc.ReconClient;
import dev.CAOproject.artilleryoptics.recon.mc.ReconView;
import dev.CAOproject.artilleryoptics.sight.ProbeResults;
import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * The overlay's Y slice. It is the probe results side view, enlarged: the same trajectories, band legend, muzzle baseline
 * and corner labels, but the terrain comes from the landing spheres (a vertical cut along the salvo's heading) instead of
 * the old ray fan, and Ctrl+scroll moves the cut sideways from the centremost probe, one block per notch, stopping at the
 * ends. x = distance from the muzzle along the salvo's heading, y = height relative to the muzzle. Columns that were never
 * observed are shaded as no data, never drawn as flat ground. While the overlay is open this replaces the small side view.
 * NOT compiled or tested through Loom yet; the geometry and the sideways model are unit-tested (hud/SliceSelfTest).
 */
public final class SliceHud {
    private static final int TERRAIN = 0xFF6E93B3;
    private static final int NO_SURFACE = 0xFF2A3A4A;
    private static final int UNKNOWN_SHADE = 0xFF4A3A18;
    private static final int UNAVAILABLE_SHADE = 0xFF1D252F;
    private static final int BASELINE = 0xFF8A9199;
    private static final int GOLD = 0xFFFFD34F;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int WHITE = 0xFFFFFFFF;
    private static final double MIN_SPAN = 32.0;
    private static final int GRAPH_HEIGHT = 52;

    private SliceHud() {}

    public static void draw(DrawContext ctx, MinecraftClient client) {
        if (client.currentScreen != null || client.player == null || !OverlayState.isOpen()) return;
        TextRenderer font = client.textRenderer;
        ProbeResults r = SightClient.results();
        SliceModel model = SliceState.model();
        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        // Stay to the left of the scope circle where the screen allows it.
        double scope = ScopeMask.radiusFor(height);
        int panelWidth = (int) Math.max(110, Math.min(200, width / 2.0 - scope - 14));
        int graphWidth = panelWidth - 6;

        TreeMap<Integer, List<ProbeResults.ProbePath>> byBand = new TreeMap<>();
        java.util.Set<Integer> salvoIds = new java.util.TreeSet<>();
        if (r.present()) for (ProbeResults.ProbePath path : r.probes()) {
            salvoIds.add(path.salvoId());
            if (path.salvoId() == r.salvoId()) byBand.computeIfAbsent(path.band(), k -> new ArrayList<>()).add(path);
        }
        int legendHeight = byBand.isEmpty() ? 0 : byBand.size() * 7 + 2;
        int panelHeight = PanelStyle.HEADER_HEIGHT + 3 + legendHeight + GRAPH_HEIGHT + 3 + PanelStyle.FOOTER_HEIGHT;
        int x0 = 8;
        int top = height - 30 - panelHeight;

        if (!r.present() || r.probes().isEmpty()) {
            model.reset();
            PanelStyle.draw(ctx, font, x0, top, panelWidth, panelHeight, "Y SLICE", GOLD, "CTRL+SCROLL: MOVE SIDEWAYS", GRAY);
            PanelStyle.small(ctx, font, "NO SALVO YET", x0 + 6, top + PanelStyle.HEADER_HEIGHT + 8, GRAY);
            return;
        }

        double originX = r.originX();
        double originY = r.originY();
        double originZ = r.originZ();
        double bearing = SliceGeometry.bearingOf(r.headingX(), r.headingZ());

        // Sideways position: centred on the centremost probe, limited by how far the observed spheres reach.
        List<ReconView.Sphere> spheres = new ArrayList<>();
        for (ReconView.Sphere s : ReconClient.view().spheres()) if (s.salvoId() == r.salvoId()) spheres.add(s);
        if (spheres.isEmpty()) {
            model.sync(r.salvoId(), 0.0, 0.0);
        } else {
            ReconView.Sphere centre = spheres.get((spheres.size() - 1) / 2);
            double centreLateral = SliceGeometry.lateralOf(originX, originZ, bearing, centre.x(), centre.z());
            double reach = 0.0;
            for (ReconView.Sphere s : spheres) {
                reach = Math.max(reach, Math.abs(SliceGeometry.lateralOf(originX, originZ, bearing, s.x(), s.z()) - centreLateral));
            }
            model.sync(r.salvoId(), centreLateral, reach + SphereObservation.RADIUS);
        }

        // Extent of the drawing: the salvo's farthest point, in 50 block steps, at least 100.
        double maxDist = 100.0;
        for (ProbeResults.ProbePath path : r.probes()) for (float d : path.dist()) maxDist = Math.max(maxDist, d);
        maxDist = Math.ceil(maxDist / 50.0) * 50.0;

        SliceGeometry.Line line = SliceGeometry.line(originX, originZ, bearing, model.lateral(), maxDist);
        List<TerrainMap.Sample> profile = ReconClient.terrain().profile(line.x0(), line.z0(), line.x1(), line.z1(), maxDist / graphWidth);

        double low = 0.0;
        double high = 0.0;
        for (ProbeResults.ProbePath path : r.probes()) for (float rel : path.rel()) {
            low = Math.min(low, rel);
            high = Math.max(high, rel);
        }
        TerrainMap.Column[] columns = new TerrainMap.Column[graphWidth];
        for (int i = 0; i < graphWidth; i++) {
            columns[i] = profile.get(Math.min(i, profile.size() - 1)).column();
            if (columns[i].state() == TerrainMap.State.SURFACE) {
                double rel = columns[i].topY() - originY;
                low = Math.min(low, rel);
                high = Math.max(high, rel);
            }
        }
        double[] window = SliceGeometry.verticalWindow(low, high, MIN_SPAN);

        PanelStyle.draw(ctx, font, x0, top, panelWidth, panelHeight,
            String.format("Y SLICE  SALVO #%d%s  SIDE %+d", r.salvoId(),
                salvoIds.size() > 1 ? " (+" + (salvoIds.size() - 1) + " PRIOR)" : "", model.offset()), GOLD,
            "CTRL+SCROLL: MOVE SIDEWAYS", GRAY);

        // Band legend, one line per band, same wording as the held-item side view.
        int row = 0;
        int legendTop = top + PanelStyle.HEADER_HEIGHT + 3;
        for (Map.Entry<Integer, List<ProbeResults.ProbePath>> entry : byBand.entrySet()) {
            int bandIndex = entry.getKey();
            String label = bandIndex >= 0 ? RangeBand.of(bandIndex).label() : "FAN";
            int color = ArtilleryOpticsHud.PROBE_COLORS[(bandIndex >= 0 ? bandIndex : 0) % ArtilleryOpticsHud.PROBE_COLORS.length];
            PanelStyle.clipped(ctx, font, label + " x" + entry.getValue().size() + "  " + ArtilleryOpticsHud.bandSummary(entry.getValue()),
                x0 + 3, legendTop + row * 7, panelWidth - 4, color);
            row++;
        }

        int gx = x0 + 3;
        int gy = legendTop + legendHeight;
        double sx = (double) graphWidth / maxDist;
        double sy = (GRAPH_HEIGHT - 1) / (window[1] - window[0]);

        // Terrain from the spheres: observed surfaces light, observed-but-empty marked, never observed shaded.
        for (int i = 0; i < graphWidth; i++) {
            TerrainMap.Column column = columns[i];
            switch (column.state()) {
                case SURFACE -> {
                    int topRow = rowOf(column.topY() - originY, window, gy, sy);
                    ctx.fill(gx + i, topRow, gx + i + 1, gy + GRAPH_HEIGHT, TERRAIN);
                }
                case NO_SURFACE -> ctx.fill(gx + i, gy + GRAPH_HEIGHT - 2, gx + i + 1, gy + GRAPH_HEIGHT, NO_SURFACE);
                case UNKNOWN -> { if (i % 3 == 0) ctx.fill(gx + i, gy, gx + i + 1, gy + GRAPH_HEIGHT, UNKNOWN_SHADE); }
                case UNAVAILABLE -> { if (i % 4 == 0) ctx.fill(gx + i, gy, gx + i + 1, gy + GRAPH_HEIGHT, UNAVAILABLE_SHADE); }
            }
        }
        int base = rowOf(0.0, window, gy, sy);
        ctx.fill(gx, base, gx + graphWidth, base + 1, BASELINE);

        // Trajectories and their end markers.
        for (int p = 0; p < r.probes().size(); p++) {
            ProbeResults.ProbePath path = r.probes().get(p);
            int color = ArtilleryOpticsHud.PROBE_COLORS[(path.band() >= 0 ? path.band() : p) % ArtilleryOpticsHud.PROBE_COLORS.length];
            if (path.salvoId() != r.salvoId()) color = dim(color); // earlier salvos are drawn darker
            double prevX = 0;
            double prevY = 0;
            for (int i = 0; i < path.dist().length; i++) {
                double px = gx + path.dist()[i] * sx;
                double py = rowOf(path.rel()[i], window, gy, sy);
                if (i > 0) line(ctx, prevX, prevY, px, py, color);
                prevX = px;
                prevY = py;
            }
            if (path.dist().length == 0) continue;
            int ex = (int) Math.round(prevX);
            int ey = (int) Math.round(prevY);
            if (path.status() == ProbeFlight.Status.IMPACTED) ctx.fill(ex - 1, ey - 1, ex + 2, ey + 2, color);
            else if (path.status() == ProbeFlight.Status.ACTIVE) ctx.fill(ex - 1, ey - 1, ex + 1, ey + 1, WHITE);
            else {
                ctx.fill(ex - 1, ey - 1, ex + 2, ey, color);
                ctx.fill(ex - 1, ey + 1, ex + 2, ey + 2, color);
            }
        }

        PanelStyle.small(ctx, font, String.format("%+.0f", window[1]), gx + 2, gy + 1, GRAY);
        PanelStyle.small(ctx, font, String.format("%+.0f", window[0]), gx + 2, gy + GRAPH_HEIGHT - 8, GRAY);
        String far = (int) maxDist + " blocks";
        PanelStyle.small(ctx, font, far, gx + graphWidth - (int) (font.getWidth(far) * 0.7) - 2, gy + GRAPH_HEIGHT - 8, GRAY);
    }

    /** Darker version of a colour, for earlier salvos. */
    private static int dim(int argb) {
        int r = ((argb >> 16) & 0xFF) * 45 / 100;
        int g = ((argb >> 8) & 0xFF) * 45 / 100;
        int b = (argb & 0xFF) * 45 / 100;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int rowOf(double relative, double[] window, int gy, double sy) {
        int row = gy + GRAPH_HEIGHT - 1 - (int) Math.round((relative - window[0]) * sy);
        return Math.max(gy, Math.min(gy + GRAPH_HEIGHT - 1, row));
    }

    private static void line(DrawContext ctx, double x0, double y0, double x1, double y1, int color) {
        int steps = (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0 : (double) i / steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t);
            ctx.fill(x, y, x + 1, y + 1, color);
        }
    }
}
