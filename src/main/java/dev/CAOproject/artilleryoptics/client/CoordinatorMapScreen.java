// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.coordinator.CannonState;
import dev.CAOproject.artilleryoptics.coordinator.mc.MapData;
import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.hud.mc.PanelStyle;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.map.Certainty;
import dev.CAOproject.artilleryoptics.map.GridRef;
import dev.CAOproject.artilleryoptics.map.MapTiles;
import dev.CAOproject.artilleryoptics.map.MapView;
import dev.CAOproject.artilleryoptics.recon.GridCodec;
import dev.CAOproject.artilleryoptics.recon.HeightShade;
import dev.CAOproject.artilleryoptics.util.CoordFormat;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * The Coordinator's tactical map. North is up. Layers (terrain, cannons, bearings, ranges) toggle independently. Observed terrain
 * is shaded by height relative to the selected (or first) cannon; observed-but-empty columns are dark; columns the map has no data
 * for are left blank and are never drawn as flat ground. Every cell says how certain it is in words (LIVE, CONFIRMED, STALE),
 * never by colour alone, and stale cannons show their last known state flagged as stale. Drag pans, scroll zooms around the cursor,
 * click selects a cannon. The data refreshes from the server every 5 seconds. Display only. NOT compiled or tested through Loom yet;
 * the view maths, tiling, grid references and certainty rules are unit-tested (map/MapSelfTest).
 */
public final class CoordinatorMapScreen extends Screen {
    private static final int GOLD = 0xFFFFD34F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int GREEN = 0xFF7CFC7C;
    private static final int RED = 0xFFFF5555;
    private static final int AMBER = 0xFFFFAA00;
    private static final int EMPTY = 0xFF1C2630;
    private static final int HATCH = 0xFF4A3A18;
    private static final int GRID = 0x33FFFFFF;
    private static final int MARGIN = 8;
    private static final int TOP = 26;
    private static final int SIDE_PANEL = 172;
    private static final int REFRESH_TICKS = 100;

    private MapData data;
    private final MapView view = new MapView();
    private final Map<Long, Map<Integer, Integer>> columns = new HashMap<>();
    private final Map<String, int[]> tileCache = new HashMap<>();
    private final List<ButtonWidget> layerButtons = new ArrayList<>();
    private boolean fitted;
    private int ticks;

    private boolean picked;
    private int pickedX;
    private int pickedZ;

    public CoordinatorMapScreen(MapData data) {
        super(Text.literal("Coordinator map"));
        this.data = data;
        index();
    }

    private int mapX() { return MARGIN; }
    private int mapY() { return TOP; }
    private int mapW() { return Math.max(60, width - 2 * MARGIN - SIDE_PANEL - 6); }
    private int mapH() { return Math.max(60, height - TOP - 22); }

    public void update(MapData fresh) {
        this.data = fresh;
        if (view.selected() >= fresh.cannons().size()) view.select(-1);
        index();
    }

    private static long cellKey(int cellX, int cellZ) { return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL); }

    private void index() {
        columns.clear();
        tileCache.clear();
        for (MapData.Cell cell : data.cells()) {
            Map<Integer, Integer> map = new HashMap<>();
            for (int i = 0; i + 1 < cell.pairs().length; i += 2) map.put(cell.pairs()[i], cell.pairs()[i + 1]);
            columns.put(cellKey(cell.cellX(), cell.cellZ()), map);
        }
    }

    private int[] tiles(MapData.Cell cell, int tile) {
        return tileCache.computeIfAbsent(cell.cellX() + "," + cell.cellZ() + "," + tile,
            k -> MapTiles.aggregate(columns.get(cellKey(cell.cellX(), cell.cellZ())), tile));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        view.setViewport(mapW(), mapH());
        if (!fitted) {
            fitToData();
            fitted = true;
        }
        layerButtons.clear();
        int x = MARGIN;
        for (MapView.Layer layer : MapView.Layer.values()) {
            ButtonWidget button = ButtonWidget.builder(label(layer), b -> {
                view.toggle(layer);
                b.setMessage(label(layer));
            }).dimensions(x, 3, 74, 18).build();
            layerButtons.add(button);
            addDrawableChild(button);
            x += 76;
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("FIT"), b -> fitToData()).dimensions(x, 3, 34, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> close()).dimensions(width - 24, 3, 18, 18).build());
    }

    private Text label(MapView.Layer layer) {
        return Text.literal(layer.name() + (view.layerOn(layer) ? ": ON" : ": OFF"));
    }

    private void fitToData() {
        double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (MapData.Cannon c : data.cannons()) {
            minX = Math.min(minX, c.x()); maxX = Math.max(maxX, c.x());
            minZ = Math.min(minZ, c.z()); maxZ = Math.max(maxZ, c.z());
        }
        for (MapData.Cell cell : data.cells()) {
            minX = Math.min(minX, cell.cellX() * 100.0); maxX = Math.max(maxX, cell.cellX() * 100.0 + 100);
            minZ = Math.min(minZ, cell.cellZ() * 100.0); maxZ = Math.max(maxZ, cell.cellZ() * 100.0 + 100);
        }
        if (minX > maxX) { minX = maxX = 0; minZ = maxZ = 0; }
        view.setViewport(mapW(), mapH());
        view.fit(minX, minZ, maxX, maxZ, 24);
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) CoordinatorClient.requestMap();
    }

    // ------------------------------------------------------------------- input

    private boolean inMap(double x, double y) {
        return x >= mapX() && y >= mapY() && x < mapX() + mapW() && y < mapY() + mapH();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button == 1 && inMap(mouseX, mouseY)) {
            pickedX = (int) Math.floor(view.toWorldX(mouseX - mapX()));
            pickedZ = (int) Math.floor(view.toWorldZ(mouseY - mapY()));
            picked = true;
            CoordinatorClient.pickTarget(pickedX, pickedZ);
            return true;
        }
        if (button == 0 && inMap(mouseX, mouseY)) {
            List<double[]> points = new ArrayList<>();
            for (MapData.Cannon c : data.cannons()) points.add(new double[] {view.toScreenX(c.x() + 0.5), view.toScreenY(c.z() + 0.5)});
            view.select(MapView.nearest(points, mouseX - mapX(), mouseY - mapY(), 8.0));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button == 0 && inMap(mouseX, mouseY)) {
            view.pan(deltaX, deltaY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (inMap(mouseX, mouseY) && amount != 0.0) {
            view.zoomAt(mouseX - mapX(), mouseY - mapY(), amount > 0.0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    // ----------------------------------------------------------------- drawing

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        view.setViewport(mapW(), mapH());
        TextRenderer font = textRenderer;
        int mx = mapX();
        int my = mapY();
        int mw = mapW();
        int mh = mapH();

        ctx.fill(mx - 1, my - 1, mx + mw + 1, my + mh + 1, PanelStyle.BORDER);
        ctx.fill(mx, my, mx + mw, my + mh, 0xFF080B10);
        ctx.enableScissor(mx, my, mx + mw, my + mh);
        int refY = referenceY();
        if (view.layerOn(MapView.Layer.TERRAIN)) drawTerrain(ctx, font, mx, my, mw, mh, refY);
        drawGrid(ctx, font, mx, my, mw, mh);
        drawCannons(ctx, font, mx, my);
        if (view.layerOn(MapView.Layer.DEPLOYMENTS)) drawMarkers(ctx, font, mx, my);
        ctx.disableScissor();

        drawSidePanel(ctx, font, mx + mw + 6, my, SIDE_PANEL, mh);
        if (picked) {
            int px = mx + (int) Math.round(view.toScreenX(pickedX + 0.5));
            int py = my + (int) Math.round(view.toScreenY(pickedZ + 0.5));
            if (inMap(px, py)) {
                ctx.fill(px - 4, py, px + 5, py + 1, 0xFFFFFFFF);
                ctx.fill(px, py - 4, px + 1, py + 5, 0xFFFFFFFF);
            }
        }
        String cursor = inMap(mouseX, mouseY)
            ? String.format("CURSOR  X %s  Z %s  %s", CoordFormat.of(view.toWorldX(mouseX - mx)), CoordFormat.of(view.toWorldZ(mouseY - my)),
                GridRef.of(view.toWorldX(mouseX - mx), view.toWorldZ(mouseY - my))) : "CURSOR  --";
        ctx.drawText(font, cursor + String.format("   SCALE %.2f BLOCKS/PX", view.blocksPerPixel()), mx, my + mh + 6, GRAY, false);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private int referenceY() {
        List<MapData.Cannon> cannons = data.cannons();
        if (cannons.isEmpty()) return 64;
        int selected = view.selected();
        return (selected >= 0 && selected < cannons.size() ? cannons.get(selected) : cannons.get(0)).y();
    }

    private void drawTerrain(DrawContext ctx, TextRenderer font, int mx, int my, int mw, int mh, int refY) {
        int tile = MapTiles.tileFor(view.blocksPerPixel());
        int side = MapTiles.tilesPerSide(tile);
        Provenance[] provenances = Provenance.values();
        for (MapData.Cell cell : data.cells()) {
            double worldX = cell.cellX() * 100.0;
            double worldZ = cell.cellZ() * 100.0;
            double cx0 = view.toScreenX(worldX);
            double cx1 = view.toScreenX(worldX + 100);
            double cy0 = view.toScreenY(worldZ);
            double cy1 = view.toScreenY(worldZ + 100);
            if (cx1 < 0 || cx0 > mw || cy1 < 0 || cy0 > mh) continue;
            Provenance provenance = provenances[Math.max(0, Math.min(cell.provenance(), provenances.length - 1))];
            Certainty certainty = Certainty.ofObservation(provenance, data.worldTick() - cell.tick());
            int[] tiles = tiles(cell, tile);
            for (int tx = 0; tx < side; tx++) {
                int px0 = (int) Math.floor(view.toScreenX(worldX + tx * tile));
                int px1 = Math.max(px0 + 1, (int) Math.ceil(view.toScreenX(worldX + Math.min(100, (tx + 1) * tile))));
                if (px1 < 0 || px0 > mw) continue;
                for (int tz = 0; tz < side; tz++) {
                    int value = tiles[tx * side + tz];
                    if (value == MapTiles.ABSENT) continue;
                    int py0 = (int) Math.floor(view.toScreenY(worldZ + tz * tile));
                    int py1 = Math.max(py0 + 1, (int) Math.ceil(view.toScreenY(worldZ + Math.min(100, (tz + 1) * tile))));
                    if (py1 < 0 || py0 > mh) continue;
                    int color;
                    if (value >= 2) color = HeightShade.color(value - GridCodec.Y_OFFSET - refY);
                    else if (value == 1) color = EMPTY;
                    else if ((tx + tz) % 2 == 0) color = HATCH;
                    else continue;
                    if (certainty == Certainty.STALE) color = dim(color);
                    ctx.fill(mx + px0, my + py0, mx + px1, my + py1, color);
                }
            }
            if (cx1 - cx0 >= 64) {
                PanelStyle.small(ctx, font, GridRef.ofCell(cell.cellX(), cell.cellZ()) + " " + certainty + " v" + cell.version()
                    + (cell.discrepancy() ? " DISCREPANCY" : ""), mx + (int) cx0 + 3, my + (int) cy0 + 3, certainty == Certainty.STALE ? AMBER : GREEN);
            }
        }
    }

    private void drawGrid(DrawContext ctx, TextRenderer font, int mx, int my, int mw, int mh) {
        double spacing = GridRef.CELL / view.blocksPerPixel();
        if (spacing < 4.0) return;
        double minX = view.toWorldX(0);
        double maxX = view.toWorldX(mw);
        double minZ = view.toWorldZ(0);
        double maxZ = view.toWorldZ(mh);
        for (double gx = Math.ceil(minX / GridRef.CELL) * GridRef.CELL; gx <= maxX; gx += GridRef.CELL) {
            int px = (int) Math.floor(view.toScreenX(gx));
            ctx.fill(mx + px, my, mx + px + 1, my + mh, GRID);
        }
        for (double gz = Math.ceil(minZ / GridRef.CELL) * GridRef.CELL; gz <= maxZ; gz += GridRef.CELL) {
            int py = (int) Math.floor(view.toScreenY(gz));
            ctx.fill(mx, my + py, mx + mw, my + py + 1, GRID);
        }
    }

    private void drawCannons(DrawContext ctx, TextRenderer font, int mx, int my) {
        List<MapData.Cannon> cannons = data.cannons();
        CannonState[] states = CannonState.values();
        for (int i = 0; i < cannons.size(); i++) {
            MapData.Cannon c = cannons.get(i);
            CannonState state = states[Math.max(0, Math.min(c.state(), states.length - 1))];
            double sx = view.toScreenX(c.x() + 0.5);
            double sy = view.toScreenY(c.z() + 0.5);
            int color = c.stale() ? GRAY : switch (state) {
                case OPERATIONAL -> GREEN;
                case REGISTERED -> WHITE;
                case UNAVAILABLE -> GRAY;
                case INVALID -> RED;
            };
            if (view.layerOn(MapView.Layer.RANGES) && c.reach() > 0) {
                double radius = c.reach() / view.blocksPerPixel();
                int steps = (int) Math.max(48, Math.min(720, radius * 2.0));
                for (int s = 0; s < steps; s++) {
                    double a = 2.0 * Math.PI * s / steps;
                    int px = (int) Math.round(sx + radius * Math.cos(a));
                    int py = (int) Math.round(sy + radius * Math.sin(a));
                    ctx.fill(mx + px, my + py, mx + px + 1, my + py + 1, 0x88E8B93C);
                }
            }
            if (view.layerOn(MapView.Layer.BEARINGS) && !Float.isNaN(c.bearing())) {
                double length = Math.max(24.0, Math.min(c.reach() > 0 ? c.reach() / view.blocksPerPixel() : 60.0, 400.0));
                double b = Math.toRadians(c.bearing());
                for (int d = 4; d < length; d += 3) {
                    int px = (int) Math.round(sx + Math.sin(b) * d);
                    int py = (int) Math.round(sy - Math.cos(b) * d);
                    ctx.fill(mx + px, my + py, mx + px + 1, my + py + 1, 0xFFE8B93C);
                }
            }
            if (!view.layerOn(MapView.Layer.CANNONS)) continue;
            int x = mx + (int) Math.round(sx);
            int y = my + (int) Math.round(sy);
            // Shape carries the state as well as colour: filled square operational, hollow square registered, X invalid, dot unavailable.
            switch (state) {
                case OPERATIONAL -> ctx.fill(x - 3, y - 3, x + 4, y + 4, color);
                case REGISTERED -> {
                    ctx.fill(x - 3, y - 3, x + 4, y + 4, color);
                    ctx.fill(x - 2, y - 2, x + 3, y + 3, 0xFF080B10);
                }
                case INVALID -> {
                    for (int d = -3; d <= 3; d++) {
                        ctx.fill(x + d, y + d, x + d + 1, y + d + 1, color);
                        ctx.fill(x + d, y - d, x + d + 1, y - d + 1, color);
                    }
                }
                case UNAVAILABLE -> ctx.fill(x - 1, y - 1, x + 2, y + 2, color);
            }
            if (i == view.selected()) {
                ctx.fill(x - 6, y - 6, x + 7, y - 5, GOLD);
                ctx.fill(x - 6, y + 6, x + 7, y + 7, GOLD);
                ctx.fill(x - 6, y - 6, x - 5, y + 7, GOLD);
                ctx.fill(x + 6, y - 6, x + 7, y + 7, GOLD);
            }
            PanelStyle.small(ctx, font, abbreviation(state) + (c.stale() ? "?" : "") + " G" + c.generation(), x + 8, y - 3, color);
        }
    }

    /** Spotter deployments: an upward triangle with the real minutes left before it expires. Separate from the terrain intelligence it produced. */
    private void drawMarkers(DrawContext ctx, TextRenderer font, int mx, int my) {
        for (MapData.Marker m : data.markers()) {
            int x = mx + (int) Math.round(view.toScreenX(m.x() + 0.5));
            int y = my + (int) Math.round(view.toScreenY(m.z() + 0.5));
            for (int row = 0; row < 5; row++) ctx.fill(x - row, y - 4 + row * 2 - 1, x + row + 1, y - 4 + row * 2 + 1, 0xFF55DDFF);
            PanelStyle.small(ctx, font, "SPOTTER " + m.minutesLeft() + " MIN", x + 7, y - 3, 0xFF55DDFF);
        }
    }

    private static String abbreviation(CannonState state) {
        return switch (state) {
            case OPERATIONAL -> "OP";
            case REGISTERED -> "REG";
            case UNAVAILABLE -> "N/A";
            case INVALID -> "INV";
        };
    }

    private void drawSidePanel(DrawContext ctx, TextRenderer font, int x, int y, int w, int h) {
        PanelStyle.draw(ctx, font, x, y, w, h, "COORDINATOR " + data.coordinatorId(), GOLD, "DRAG PAN  SCROLL ZOOM  CLICK SELECT", GRAY);
        int line = y + PanelStyle.HEADER_HEIGHT + 4;
        PanelStyle.small(ctx, font, data.dimension().toUpperCase(java.util.Locale.ROOT), x + 4, line, WHITE);
        line += 9;
        PanelStyle.small(ctx, font, data.cannons().size() + " CANNON(S)  " + data.cells().size() + " CELL(S)  " + data.markers().size() + " DEPLOY", x + 4, line, GRAY);
        line += 13;
        List<MapData.Cannon> cannons = data.cannons();
        int selected = view.selected();
        if (selected >= 0 && selected < cannons.size()) {
            MapData.Cannon c = cannons.get(selected);
            CannonState state = CannonState.values()[Math.max(0, Math.min(c.state(), CannonState.values().length - 1))];
            PanelStyle.small(ctx, font, new CannonIdentity(data.dimension(), c.x(), c.y(), c.z(), c.generation()).format(), x + 4, line, GOLD);
            line += 9;
            PanelStyle.small(ctx, font, "STATE " + state + (c.stale() ? " (NOT LOADED: LAST KNOWN, STALE)" : ""), x + 4, line, c.stale() ? AMBER : WHITE);
            line += 9;
            PanelStyle.small(ctx, font, Float.isNaN(c.bearing()) ? "BEARING --" : String.format("BEARING %05.1f DEG", c.bearing()), x + 4, line, WHITE);
            line += 9;
            PanelStyle.small(ctx, font, c.reach() > 0 ? String.format("REACH %.0f BLOCKS", c.reach()) : "REACH --", x + 4, line, WHITE);
            line += 9;
            PanelStyle.small(ctx, font, "GRID " + GridRef.of(c.x(), c.z()), x + 4, line, WHITE);
            line += 13;
        } else {
            PanelStyle.small(ctx, font, "NO CANNON SELECTED", x + 4, line, GRAY);
            line += 13;
        }
        PanelStyle.small(ctx, font, "CERTAINTY", x + 4, line, GOLD);
        line += 9;
        String[] legend = {"LIVE: PROBE LANDED < 30 S AGO", "CONFIRMED: SPOTTER SCAN < 30 S AGO", "STALE: OLDER, MAY HAVE CHANGED",
            "ESTIMATED: PREDICTED, NOT OBSERVED", "UNKNOWN: BLANK, NEVER OBSERVED", "HATCH: OBSERVED, NOT READABLE"};
        for (String text : legend) {
            PanelStyle.small(ctx, font, text, x + 4, line, GRAY);
            line += 8;
        }
        line += 5;
        PanelStyle.small(ctx, font, "MARKERS", x + 4, line, GOLD);
        line += 9;
        String[] markers = {"FILLED SQUARE: OPERATIONAL", "HOLLOW SQUARE: REGISTERED", "DOT: UNAVAILABLE (LAST KNOWN)", "X: INVALID (DISASSEMBLED)", "TRIANGLE: SPOTTER DEPLOYMENT"};
        for (String text : markers) {
            PanelStyle.small(ctx, font, text, x + 4, line, GRAY);
            line += 8;
        }
    }

    private static int dim(int argb) {
        int r = ((argb >> 16) & 0xFF) * 55 / 100;
        int g = ((argb >> 8) & 0xFF) * 55 / 100;
        int b = (argb & 0xFF) * 55 / 100;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
