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
import dev.CAOproject.artilleryoptics.map.CannonSelection;
import dev.CAOproject.artilleryoptics.map.MapView;
import dev.CAOproject.artilleryoptics.map.RotationReadout;
import dev.CAOproject.artilleryoptics.coordinator.mc.OrderStatus;
import dev.CAOproject.artilleryoptics.map.TerrainPalette;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorNetworking;
import dev.CAOproject.artilleryoptics.recon.GridCodec;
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
    private static final int GRID = 0x55101820;
    private static final int RANGE_RING = 0xDDFF4FD8;
    private static final int BEARING_LINE = 0xFFFF4FD8;
    private static final int LABEL_BACK = 0xB0000000;
    private static final int ORDER = 0xFF00F0FF;
    private static final int ORDER_POLL_TICKS = 10;
    private static final int ARM_TICKS = 60;
    private static final int ARM_VOLLEY = 2;
    private static final int STATUS_TICKS = 160;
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

    private final Map<String, OrderStatus> orders = new HashMap<>();
    private final CannonSelection selection = new CannonSelection();
    private boolean impactMode;
    private boolean pendingClear;
    private boolean dragged;
    private ButtonWidget modeButton;
    private ButtonWidget volleyButton;
    private ButtonWidget stopButton;
    private ButtonWidget fireButton;
    private ButtonWidget aimFireButton;
    private int armedMode = -1;
    private int armedUntil;
    private String status = "";
    private int statusUntil;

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
        armedMode = -1;
        List<String> valid = new ArrayList<>();
        for (MapData.Cannon c : fresh.cannons()) valid.add(keyOf(c));
        selection.retain(valid);
        index();
        syncPrimary();
        refreshFireButtons();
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
        int panelX = mapX() + mapW() + 6;
        int half = (SIDE_PANEL - 2) / 2;
        fireButton = ButtonWidget.builder(Text.literal("FIRE"), b -> pressFire(CoordinatorNetworking.FIRE_NOW))
            .dimensions(panelX, height - 20, half, 18).build();
        aimFireButton = ButtonWidget.builder(Text.literal("AIM + FIRE"), b -> pressFire(CoordinatorNetworking.FIRE_AT_PICK))
            .dimensions(panelX + half + 2, height - 20, half, 18).build();
        addDrawableChild(fireButton);
        addDrawableChild(aimFireButton);
        int third = (SIDE_PANEL - 4) / 3;
        modeButton = ButtonWidget.builder(Text.literal("SIMUL"), b -> {
            impactMode = !impactMode;
            armedMode = -1;
            refreshFireButtons();
        }).dimensions(panelX, height - 42, third, 18).build();
        volleyButton = ButtonWidget.builder(Text.literal("VOLLEY"), b -> pressVolley())
            .dimensions(panelX + third + 2, height - 42, third, 18).build();
        stopButton = ButtonWidget.builder(Text.literal("STOP"), b -> {
            CoordinatorClient.requestVolley(CoordinatorNetworking.VOLLEY_STOP, List.of(), 0, 0);
            armedMode = -1;
            refreshFireButtons();
        }).dimensions(panelX + 2 * (third + 2), height - 42, third, 18).build();
        addDrawableChild(modeButton);
        addDrawableChild(volleyButton);
        addDrawableChild(stopButton);
        refreshFireButtons();
    }

    // ------------------------------------------------------------- fire button

    private MapData.Cannon selectedCannon() {
        int i = view.selected();
        return i >= 0 && i < data.cannons().size() ? data.cannons().get(i) : null;
    }

    private boolean canFire(MapData.Cannon c) {
        return c != null && !c.stale() && c.state() != CannonState.INVALID.ordinal() && c.state() != CannonState.UNAVAILABLE.ordinal();
    }

    /** Two clicks: the first arms the button, the second (within 3 seconds, same button) sends the request. */
    private void pressFire(byte mode) {
        MapData.Cannon c = selectedCannon();
        if (!canFire(c)) return;
        if (mode == CoordinatorNetworking.FIRE_AT_PICK && !picked) {
            showStatus("Right-click the map to pick a target first.");
            return;
        }
        if (armedMode == mode && ticks < armedUntil) {
            armedMode = -1;
            CoordinatorClient.requestFire(mode, c, pickedX, pickedZ);
            showStatus("Sent...");
        } else {
            armedMode = mode;
            armedUntil = ticks + ARM_TICKS;
        }
        refreshFireButtons();
    }

    private static String keyOf(MapData.Cannon c) { return OrderStatus.key(c.x(), c.y(), c.z(), c.generation()); }

    private int indexOfKey(String key) {
        if (key == null) return -1;
        for (int i = 0; i < data.cannons().size(); i++) if (keyOf(data.cannons().get(i)).equals(key)) return i;
        return -1;
    }

    /** The primary selected cannon drives the single-cannon controls and the reference height. */
    private void syncPrimary() { view.select(indexOfKey(selection.primary())); }

    private List<MapData.Cannon> chosenCannons() {
        List<MapData.Cannon> out = new ArrayList<>();
        for (String key : selection.keys()) {
            int i = indexOfKey(key);
            if (i >= 0) out.add(data.cannons().get(i));
        }
        return out;
    }

    private boolean canVolley() {
        List<MapData.Cannon> chosen = chosenCannons();
        if (chosen.isEmpty() || chosen.size() > CoordinatorNetworking.MAX_VOLLEY_CANNONS || !picked) return false;
        for (MapData.Cannon c : chosen) if (!canFire(c)) return false;
        return true;
    }

    /** Two clicks, like the FIRE buttons: arm, then send within 3 seconds. */
    private void pressVolley() {
        if (!picked) {
            showStatus("Right-click the map to pick a target first.");
            return;
        }
        if (!canVolley()) {
            showStatus("Every selected cannon must be loaded and usable.");
            return;
        }
        if (armedMode == ARM_VOLLEY && ticks < armedUntil) {
            armedMode = -1;
            List<int[]> list = new ArrayList<>();
            for (MapData.Cannon c : chosenCannons()) list.add(new int[] {c.x(), c.y(), c.z(), c.generation()});
            CoordinatorClient.requestVolley(impactMode ? CoordinatorNetworking.VOLLEY_IMPACT : CoordinatorNetworking.VOLLEY_SIMULTANEOUS, list, pickedX, pickedZ);
            showStatus("Sent...");
        } else {
            armedMode = ARM_VOLLEY;
            armedUntil = ticks + ARM_TICKS;
        }
        refreshFireButtons();
    }

    private void refreshFireButtons() {
        if (fireButton == null || aimFireButton == null) return;
        if (armedMode >= 0 && ticks >= armedUntil) armedMode = -1;
        MapData.Cannon c = selectedCannon();
        boolean ok = canFire(c);
        fireButton.active = ok;
        aimFireButton.active = ok && picked;
        if (modeButton != null) {
            modeButton.setMessage(Text.literal(impactMode ? "IMPACT" : "SIMUL"));
            volleyButton.active = canVolley();
            volleyButton.setMessage(Text.literal(armedMode == ARM_VOLLEY ? "CONFIRM" : "VOLLEY"));
            stopButton.active = true;
        }
        fireButton.setMessage(Text.literal(armedMode == CoordinatorNetworking.FIRE_NOW ? "CONFIRM FIRE" : "FIRE"));
        aimFireButton.setMessage(Text.literal(armedMode == CoordinatorNetworking.FIRE_AT_PICK ? "CONFIRM" : "AIM + FIRE"));
    }

    /** The rotation orders from the server's latest answer; replaces the previous ones (a cannon that is missing has no order any more). */
    public void setOrders(List<OrderStatus> fresh) {
        orders.clear();
        for (OrderStatus o : fresh) orders.put(o.key(), o);
    }

    private OrderStatus orderOf(MapData.Cannon c) {
        return orders.get(OrderStatus.key(c.x(), c.y(), c.z(), c.generation()));
    }

    public void showStatus(String text) {
        status = text;
        statusUntil = ticks + STATUS_TICKS;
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
        refreshFireButtons();
        if (ticks % ORDER_POLL_TICKS == 0) CoordinatorClient.requestOrders();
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
            armedMode = -1;
            refreshFireButtons();
            CoordinatorClient.pickTarget(pickedX, pickedZ);
            return true;
        }
        if (button == 0 && inMap(mouseX, mouseY)) {
            List<double[]> points = new ArrayList<>();
            for (MapData.Cannon c : data.cannons()) points.add(new double[] {view.toScreenX(c.x() + 0.5), view.toScreenY(c.z() + 0.5)});
            int idx = MapView.nearest(points, mouseX - mapX(), mouseY - mapY(), 8.0);
            boolean additive = hasShiftDown() || hasControlDown();
            if (idx >= 0) {
                selection.clickCannon(keyOf(data.cannons().get(idx)), additive);
                pendingClear = false;
            } else {
                // Empty map: clear only if this turns out to be a click and not the start of a pan.
                pendingClear = !additive;
                dragged = false;
            }
            syncPrimary();
            armedMode = -1;
            refreshFireButtons();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && pendingClear && !dragged) {
            selection.clear();
            syncPrimary();
            armedMode = -1;
            refreshFireButtons();
        }
        pendingClear = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Ctrl+A selects every cannon that can be used. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_A && hasControlDown()) {
            List<String> all = new ArrayList<>();
            for (MapData.Cannon c : data.cannons()) if (canFire(c)) all.add(keyOf(c));
            selection.selectAll(all);
            syncPrimary();
            armedMode = -1;
            refreshFireButtons();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (button == 0 && inMap(mouseX, mouseY)) {
            dragged = true;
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

        drawSidePanel(ctx, font, mx + mw + 6, my, SIDE_PANEL, mh - 22);
        if (picked) {
            int px = mx + (int) Math.round(view.toScreenX(pickedX + 0.5));
            int py = my + (int) Math.round(view.toScreenY(pickedZ + 0.5));
            if (inMap(px, py)) {
                ctx.fill(px - 4, py, px + 5, py + 1, 0xFFFFFFFF);
                ctx.fill(px, py - 4, px + 1, py + 5, 0xFFFFFFFF);
            }
        }
        drawHeightLegend(ctx, font, mx + 6, my + mh - 26);
        if (ticks < statusUntil && !status.isEmpty()) {
            int w = Math.min(mw - 12, (int) Math.ceil(font.getWidth(status) * 0.7) + 8);
            ctx.fill(mx + 6, my + 6, mx + 6 + w, my + 17, 0xE0000000);
            PanelStyle.small(ctx, font, status, mx + 10, my + 9, GOLD);
        }
        String cursor = inMap(mouseX, mouseY)
            ? String.format("CURSOR  X %s  Z %s  %s", CoordFormat.of(view.toWorldX(mouseX - mx)), CoordFormat.of(view.toWorldZ(mouseY - my)),
                GridRef.of(view.toWorldX(mouseX - mx), view.toWorldZ(mouseY - my))) : "CURSOR  --";
        ctx.drawText(font, cursor + String.format("   SCALE %.2f BLOCKS/PX", view.blocksPerPixel()), mx, my + mh + 6, GRAY, false);
        super.render(ctx, mouseX, mouseY, delta);
    }

    /** Bottom-left of the map: the terrain colour ramp, low to high, relative to the reference cannon. */
    private void drawHeightLegend(DrawContext ctx, TextRenderer font, int x, int y) {
        if (!view.layerOn(MapView.Layer.TERRAIN)) return;
        int n = TerrainPalette.steps();
        int cell = 7;
        int w = n * cell;
        ctx.fill(x - 3, y - 11, x + w + 3, y + 17, 0xB0000000);
        PanelStyle.small(ctx, font, "-" + TerrainPalette.RANGE, x, y - 9, WHITE);
        PanelStyle.small(ctx, font, "+" + TerrainPalette.RANGE, x + w - 14, y - 9, WHITE);
        for (int i = 0; i < n; i++) ctx.fill(x + i * cell, y, x + (i + 1) * cell, y + 7, TerrainPalette.stepColor(i));
        PanelStyle.small(ctx, font, "BLOCKS VS CANNON", x, y + 9, GRAY);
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
                    if (value >= 2) {
                        color = TerrainPalette.color(value - GridCodec.Y_OFFSET - refY);
                        int east = tx + 1 < side ? tiles[(tx + 1) * side + tz] : MapTiles.ABSENT;
                        int south = tz + 1 < side ? tiles[tx * side + tz + 1] : MapTiles.ABSENT;
                        if (east >= 2 && south >= 2) color = TerrainPalette.relief(color, (east - value) + (south - value));
                    }
                    else if (value == 1) color = EMPTY;
                    else if ((tx + tz) % 2 == 0) color = HATCH;
                    else continue;
                    if (certainty == Certainty.STALE) color = dim(color);
                    ctx.fill(mx + px0, my + py0, mx + px1, my + py1, color);
                }
            }
            if (cx1 - cx0 >= 64) {
                ctx.fill(mx + (int) cx0 + 1, my + (int) cy0 + 1, mx + (int) cx0 + 150, my + (int) cy0 + 12, LABEL_BACK);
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
                    ctx.fill(mx + px, my + py, mx + px + 2, my + py + 2, RANGE_RING);
                }
            }
            if (view.layerOn(MapView.Layer.BEARINGS) && !Float.isNaN(c.bearing())) {
                double length = Math.max(24.0, Math.min(c.reach() > 0 ? c.reach() / view.blocksPerPixel() : 60.0, 400.0));
                double b = Math.toRadians(c.bearing());
                for (int d = 4; d < length; d += 3) {
                    int px = (int) Math.round(sx + Math.sin(b) * d);
                    int py = (int) Math.round(sy - Math.cos(b) * d);
                    ctx.fill(mx + px, my + py, mx + px + 2, my + py + 2, BEARING_LINE);
                }
            }
            if (!view.layerOn(MapView.Layer.CANNONS)) continue;
            int x = mx + (int) Math.round(sx);
            int y = my + (int) Math.round(sy);
            OrderStatus order = orderOf(c);
            if (order != null) drawOrder(ctx, font, sx, sy, order, mx, my);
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
            if (selection.contains(keyOf(c))) {
                ctx.fill(x - 6, y - 6, x + 7, y - 5, GOLD);
                ctx.fill(x - 6, y + 6, x + 7, y + 7, GOLD);
                ctx.fill(x - 6, y - 6, x - 5, y + 7, GOLD);
                ctx.fill(x + 6, y - 6, x + 7, y + 7, GOLD);
                if (i == view.selected()) {
                    ctx.fill(x - 7, y - 7, x + 8, y - 6, GOLD);
                    ctx.fill(x - 7, y + 7, x + 8, y + 8, GOLD);
                    ctx.fill(x - 7, y - 7, x - 6, y + 8, GOLD);
                    ctx.fill(x + 7, y - 7, x + 8, y + 8, GOLD);
                }
            }
            String label = abbreviation(state) + (c.stale() ? "?" : "") + " G" + c.generation();
            if (order != null) {
                label += "  " + RotationReadout.label(order.state(), RotationReadout.remaining(order.bearingError(), order.elevationError()), order.fireOnArrival());
            }
            ctx.fill(x + 6, y - 5, x + 10 + (int) Math.ceil(font.getWidth(label) * 0.7), y + 4, LABEL_BACK);
            PanelStyle.small(ctx, font, label, x + 8, y - 3, color);
        }
    }

    /** A dashed line from the turning cannon to the point it is turning towards, with a crosshair on that point. */
    private void drawOrder(DrawContext ctx, TextRenderer font, double sx, double sy, OrderStatus o, int mx, int my) {
        double tx = view.toScreenX(o.targetX());
        double ty = view.toScreenY(o.targetZ());
        double dx = tx - sx;
        double dy = ty - sy;
        double length = Math.sqrt(dx * dx + dy * dy);
        int steps = (int) Math.min(2000, Math.floor(length / 4.0));
        for (int i = 0; i < steps; i += 2) {
            int px = mx + (int) Math.round(sx + dx * i / steps);
            int py = my + (int) Math.round(sy + dy * i / steps);
            ctx.fill(px, py, px + 2, py + 2, ORDER);
        }
        int x = mx + (int) Math.round(tx);
        int y = my + (int) Math.round(ty);
        ctx.fill(x - 6, y - 1, x + 7, y + 2, 0xFF000000);
        ctx.fill(x - 1, y - 6, x + 2, y + 7, 0xFF000000);
        ctx.fill(x - 5, y, x + 6, y + 1, ORDER);
        ctx.fill(x, y - 5, x + 1, y + 6, ORDER);
        PanelStyle.small(ctx, font, o.high() ? "TGT HIGH" : "TGT LOW", x + 8, y - 3, ORDER);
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
        PanelStyle.draw(ctx, font, x, y, w, h, "COORDINATOR " + data.coordinatorId(), GOLD, "DRAG PAN  SCROLL ZOOM  CLICK SELECT  RIGHT-CLICK TARGET", GRAY);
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
            line += 9;
            OrderStatus order = orderOf(c);
            if (order != null) {
                PanelStyle.small(ctx, font, "ORDER " + RotationReadout.stateText(order.state()), x + 4, line, ORDER);
                line += 9;
                PanelStyle.small(ctx, font, String.format("TARGET %.0f %.0f %.0f  %s", order.targetX(), order.targetY(), order.targetZ(), order.high() ? "HIGH" : "LOW"), x + 4, line, WHITE);
                line += 9;
                PanelStyle.small(ctx, font, "TO GO BRG " + RotationReadout.signed(order.bearingError()) + "  ELEV " + RotationReadout.signed(order.elevationError()) + " DEG", x + 4, line, WHITE);
                line += 9;
                if (order.fireOnArrival()) {
                    PanelStyle.small(ctx, font, "FIRES ON ARRIVAL", x + 4, line, AMBER);
                    line += 9;
                }
            }
            line += 4;
        } else {
            PanelStyle.small(ctx, font, "NO CANNON SELECTED", x + 4, line, GRAY);
            line += 13;
        }
        PanelStyle.small(ctx, font, selection.size() + " SELECTED  (SHIFT-CLICK ADD, CTRL+A ALL)", x + 4, line, selection.size() > 1 ? GOLD : GRAY);
        line += 9;
        PanelStyle.small(ctx, font, "VOLLEY " + (impactMode ? "SYNCHRONIZED IMPACT" : "SIMULTANEOUS FIRE")
            + (picked ? String.format("  AT %d %d", pickedX, pickedZ) : "  (PICK TARGET)"), x + 4, line, WHITE);
        line += 13;
        PanelStyle.small(ctx, font, "CERTAINTY", x + 4, line, GOLD);
        line += 9;
        String[] legend = {"LIVE: PROBE LANDED < 30 S AGO", "CONFIRMED: SPOTTER SCAN < 30 S AGO", "STALE: OLDER, MAY HAVE CHANGED",
            "ESTIMATED: PREDICTED, NOT OBSERVED", "UNKNOWN: BLANK, NEVER OBSERVED", "HATCH: OBSERVED, NOT READABLE"};
        for (String text : legend) {
            if (line + 8 > y + h - PanelStyle.FOOTER_HEIGHT) break;
            PanelStyle.small(ctx, font, text, x + 4, line, GRAY);
            line += 8;
        }
        line += 5;
        PanelStyle.small(ctx, font, "MARKERS", x + 4, line, GOLD);
        line += 9;
        String[] markers = {"FILLED SQUARE: OPERATIONAL", "HOLLOW SQUARE: REGISTERED", "DOT: UNAVAILABLE (LAST KNOWN)", "X: INVALID (DISASSEMBLED)", "TRIANGLE: SPOTTER DEPLOYMENT"};
        for (String text : markers) {
            if (line + 8 > y + h - PanelStyle.FOOTER_HEIGHT) break;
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
