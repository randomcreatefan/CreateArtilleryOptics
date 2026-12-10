// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud.mc;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.client.OverlayState;
import dev.CAOproject.artilleryoptics.coordinator.mc.MapData;
import dev.CAOproject.artilleryoptics.recon.HeightShade;
import dev.CAOproject.artilleryoptics.recon.RadarProjection;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import dev.CAOproject.artilleryoptics.recon.TerrainMap;
import dev.CAOproject.artilleryoptics.recon.mc.ReconClient;
import dev.CAOproject.artilleryoptics.recon.mc.ReconView;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * XZ radar, top right, drawn only while the sight overlay is open. North is up; the cannon mount is the centre. Observed
 * surfaces are shaded by height relative to the cannon, observed-but-empty columns are dark, and everything that was never
 * observed is hatched: unknown terrain is never drawn as flat. Faint lines mark the world's 100 block cells. Landing
 * points are crosses (green LIVE, grey STALE); the player is the blue diamond; Spotter deployments read back from the Coordinators
 * the cannon is registered on are cyan triangles, and their terrain fills what the cannon's own probes have not seen. NOT compiled or tested through Loom yet;
 * the projection, shading and radius rules are unit-tested (recon/RadarSelfTest).
 */
public final class RadarHud {
    private static final int EMPTY = 0xFF1C2630;
    private static final int HATCH_UNKNOWN = 0xCC9C7A3A;
    private static final int HATCH_UNAVAILABLE = 0x55AAAAAA;
    private static final int GRID = 0x33FFFFFF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF7CFC7C;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int PLAYER = 0xFF55AAFF;
    private static final int GOLD = 0xFFFFD34F;
    private static final int SPOTTER = 0xFF55DDFF;
    private static final double GRID_CELL = 100.0;

    // Cache of the pixel runs, rebuilt only when what they depend on changes.
    private static final List<int[]> RUNS = new ArrayList<>(); // x, y, width, colour
    private static long cacheVersion = Long.MIN_VALUE;
    private static long cacheIntelVersion = Long.MIN_VALUE;
    private static double cacheX;
    private static double cacheZ;
    private static double cacheRadius;
    private static int cacheSize;
    private static int cacheMountY;

    private RadarHud() {}

    public static void draw(DrawContext ctx, MinecraftClient client) {
        if (client.currentScreen != null || client.player == null || !OverlayState.isOpen()) return;
        ItemStack held = SightLink.held(client.player);
        SightLink.Target target = held == null ? null : SightLink.read(held);
        if (target == null) return;

        double cx = target.pos().getX() + 0.5;
        double cz = target.pos().getZ() + 0.5;
        int mountY = target.pos().getY();
        List<ReconView.Sphere> spheres = ReconClient.view().spheres();

        double farthest = 0.0;
        for (ReconView.Sphere s : spheres) farthest = Math.max(farthest, Math.hypot(s.x() - cx, s.z() - cz));
        for (MapData.Marker m : ReconClient.markers()) farthest = Math.max(farthest, Math.hypot(m.x() - cx, m.z() - cz));
        double radius = RadarProjection.fitRadius(farthest + SphereObservation.RADIUS);

        int width = ctx.getScaledWindowWidth();
        int height = ctx.getScaledWindowHeight();
        int size = Math.max(64, Math.min(120, (int) Math.min(width / 4.0, height * 0.3)));
        int panelHeight = PanelStyle.HEADER_HEIGHT + size + PanelStyle.FOOTER_HEIGHT;
        int x0 = width - size - 10;
        int top = 36; // below the overlay's close button
        int y0 = top + PanelStyle.HEADER_HEIGHT;
        RadarProjection projection = new RadarProjection(cx, cz, radius, size);

        rebuildIfNeeded(projection, mountY);

        TextRenderer font = client.textRenderer;
        boolean readback = ReconClient.intelActive();
        PanelStyle.draw(ctx, font, x0, top, size, panelHeight, String.format("RADAR  R%.0f  N UP", radius), GOLD,
            readback ? "HATCH = NO DATA  +COORD" : "HATCH = NO DATA", GRAY);
        for (int[] run : RUNS) ctx.fill(x0 + run[0], y0 + run[1], x0 + run[0] + run[2], y0 + run[1] + 1, run[3]);
        drawGrid(ctx, projection, x0, y0, size);

        for (ReconView.Sphere s : spheres) {
            double px = projection.pixelX(s.x());
            double py = projection.pixelY(s.z());
            if (projection.inside(px, py)) cross(ctx, x0 + (int) px, y0 + (int) py, s.live() ? GREEN : GRAY);
        }
        for (MapData.Marker m : ReconClient.markers()) {
            double px = projection.pixelX(m.x() + 0.5);
            double py = projection.pixelY(m.z() + 0.5);
            if (projection.inside(px, py)) triangle(ctx, x0 + (int) px, y0 + (int) py, SPOTTER);
        }
        double ppx = projection.pixelX(client.player.getX());
        double ppy = projection.pixelY(client.player.getZ());
        if (projection.inside(ppx, ppy)) diamond(ctx, x0 + (int) ppx, y0 + (int) ppy, PLAYER);
        int mx = x0 + size / 2;
        int my = y0 + size / 2;
        ctx.fill(mx - 1, my - 1, mx + 2, my + 2, WHITE);
    }

    private static void rebuildIfNeeded(RadarProjection p, int mountY) {
        long version = ReconClient.terrainVersion();
        long intelVersion = ReconClient.intelVersion();
        if (version == cacheVersion && intelVersion == cacheIntelVersion && p.centerX() == cacheX && p.centerZ() == cacheZ && p.radiusBlocks() == cacheRadius
            && p.sizePixels() == cacheSize && mountY == cacheMountY) {
            return;
        }
        cacheVersion = version;
        cacheIntelVersion = intelVersion;
        cacheX = p.centerX();
        cacheZ = p.centerZ();
        cacheRadius = p.radiusBlocks();
        cacheSize = p.sizePixels();
        cacheMountY = mountY;
        RUNS.clear();
        TerrainMap map = ReconClient.terrain();
        TerrainMap intel = ReconClient.intel();
        for (int py = 0; py < p.sizePixels(); py++) {
            int runStart = 0;
            int runColor = 0;
            for (int px = 0; px <= p.sizePixels(); px++) {
                int color = px == p.sizePixels() ? 0 : colorAt(map, intel, p, px, py, mountY);
                if (color != runColor) {
                    if (runColor != 0) RUNS.add(new int[] {runStart, py, px - runStart, runColor});
                    runStart = px;
                    runColor = color;
                }
            }
        }
    }

    /** Colour of one radar pixel, 0 when it is left transparent (the gaps of a hatch). */
    private static int colorAt(TerrainMap map, TerrainMap intel, RadarProjection p, int px, int py, int mountY) {
        int wx = (int) Math.floor(p.worldX(px));
        int wz = (int) Math.floor(p.worldZ(py));
        // The cannon's own probes and what its Coordinators know: the better, newer observation of each column.
        TerrainMap.Column column = TerrainMap.best(map.column(wx, wz), intel.column(wx, wz));
        return switch (column.state()) {
            case SURFACE -> HeightShade.color(column.topY() - mountY);
            case NO_SURFACE -> EMPTY;
            case UNKNOWN -> (px + py) % 3 == 0 ? HATCH_UNKNOWN : 0;
            case UNAVAILABLE -> (px + py) % 4 == 0 ? HATCH_UNAVAILABLE : 0;
        };
    }

    private static void drawGrid(DrawContext ctx, RadarProjection p, int x0, int y0, int size) {
        double minX = p.centerX() - p.radiusBlocks();
        double maxX = p.centerX() + p.radiusBlocks();
        for (double gx = Math.ceil(minX / GRID_CELL) * GRID_CELL; gx < maxX; gx += GRID_CELL) {
            int px = (int) Math.floor(p.pixelX(gx));
            if (px >= 0 && px < size) ctx.fill(x0 + px, y0, x0 + px + 1, y0 + size, GRID);
        }
        double minZ = p.centerZ() - p.radiusBlocks();
        double maxZ = p.centerZ() + p.radiusBlocks();
        for (double gz = Math.ceil(minZ / GRID_CELL) * GRID_CELL; gz < maxZ; gz += GRID_CELL) {
            int py = (int) Math.floor(p.pixelY(gz));
            if (py >= 0 && py < size) ctx.fill(x0, y0 + py, x0 + size, y0 + py + 1, GRID);
        }
    }

    private static void cross(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x - 2, y, x + 3, y + 1, color);
        ctx.fill(x, y - 2, x + 1, y + 3, color);
    }

    private static void triangle(DrawContext ctx, int x, int y, int color) {
        for (int row = 0; row < 4; row++) ctx.fill(x - row, y - 3 + row * 2, x + row + 1, y - 3 + row * 2 + 2, color);
    }

    private static void diamond(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y - 2, x + 1, y + 3, color);
        ctx.fill(x - 2, y, x + 3, y + 1, color);
        ctx.fill(x - 1, y - 1, x + 2, y + 2, color);
    }
}
