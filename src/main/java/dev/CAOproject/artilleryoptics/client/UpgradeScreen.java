// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.ScrollModel;
import dev.CAOproject.artilleryoptics.sight.SightNetworking;
import dev.CAOproject.artilleryoptics.sight.UpgradeInfo;
import dev.CAOproject.artilleryoptics.sight.UpgradeService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Upgrade menu for the held Designator. It only displays what the server sent and asks the server to buy a tier;
 * the server recomputes the price and checks the real inventory. Affordability shown here is advisory.
 * The tier list scrolls with the mouse wheel when it is taller than the window.
 */
public final class UpgradeScreen extends Screen {
    private static final int GOLD = 0xFFFFD34F;
    private static final int GREEN = 0xFF7CFC7C;
    private static final int RED = 0xFFFF5555;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int LIST_TOP = 40;
    private static final int BOTTOM_MARGIN = 12;

    private UpgradeInfo info;
    private final ScrollModel scroll = new ScrollModel();
    private final List<ButtonWidget> buyButtons = new ArrayList<>();

    public UpgradeScreen(UpgradeInfo info) {
        super(Text.literal("Designator upgrades"));
        this.info = info;
    }

    public void update(UpgradeInfo fresh) {
        this.info = fresh;
        clearChildren();
        init();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private DesignatorTier current() {
        DesignatorTier[] tiers = DesignatorTier.values();
        return tiers[Math.max(0, Math.min(info.currentTier(), tiers.length - 1))];
    }

    /** Sum of step costs for every upgradable tier above the current one up to and including the target. */
    private Map<String, Integer> cumulative(DesignatorTier target) {
        Map<String, Integer> total = new LinkedHashMap<>();
        for (DesignatorTier tier : DesignatorTier.values()) {
            if (!tier.isUpgradable() || !tier.isHigherThan(current()) || tier.isHigherThan(target)) continue;
            if (tier.ordinal() >= info.stepCosts().size()) continue;
            info.stepCosts().get(tier.ordinal()).forEach((item, count) -> total.merge(item, count, Integer::sum));
        }
        return total;
    }

    private Item resolve(String id) {
        Identifier identifier = Identifier.tryParse(id);
        return identifier == null ? null : Registries.ITEM.getOrEmpty(identifier).orElse(null);
    }

    private boolean affordable(DesignatorTier target) {
        for (Map.Entry<String, Integer> entry : cumulative(target).entrySet()) {
            Item item = resolve(entry.getKey());
            if (item == null || client == null || client.player == null
                || UpgradeService.count(client.player, item) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    private int lineHeight() {
        return textRenderer.fontHeight + 1;
    }

    /** One header line plus one line per ingredient (or "Free"), plus padding; tall tiers get tall rows so rows never overlap. */
    private int rowHeightOf(DesignatorTier tier) {
        return (1 + Math.max(1, cumulative(tier).size())) * lineHeight() + 10;
    }

    private int rowTopOf(List<DesignatorTier> higher, int index) {
        int top = 0;
        for (int i = 0; i < index; i++) top += rowHeightOf(higher.get(i));
        return top;
    }

    private int contentHeight(List<DesignatorTier> higher) {
        return rowTopOf(higher, higher.size());
    }

    private int viewHeight() {
        return Math.max(0, height - LIST_TOP - BOTTOM_MARGIN);
    }

    private void refreshScrollSizes() {
        scroll.setSizes(contentHeight(current().higherTiers()), viewHeight());
    }

    @Override
    protected void init() {
        buyButtons.clear();
        List<DesignatorTier> higher = current().higherTiers();
        int left = Math.max(10, width / 2 - 160);
        for (DesignatorTier tier : higher) {
            boolean can = affordable(tier);
            ButtonWidget buy = ButtonWidget.builder(Text.literal(can ? "UPGRADE" : "MISSING"), button -> buy(tier))
                .dimensions(left + 240, LIST_TOP, 80, 20).build();
            buy.active = can;
            buyButtons.add(buy);
            addDrawableChild(buy);
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("X"), button -> close())
            .dimensions(width - 24, 4, 20, 20).build());
        refreshScrollSizes();
    }

    private void buy(DesignatorTier tier) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(tier.ordinal());
        ClientPlayNetworking.send(SightNetworking.UPGRADE_BUY, buf);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        refreshScrollSizes();
        if (scroll.scrollBy((int) (-amount * lineHeight() * 3))) return true;
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        refreshScrollSizes();
        int left = Math.max(10, width / 2 - 160);
        ctx.drawText(textRenderer, "DESIGNATOR  " + current().displayName() + "  ("
            + current().capacity() + " probes)", left, 14, GOLD, true);
        ctx.drawText(textRenderer, "Each cost is the total from your current tier. Items come from your inventory.", left, 26, GRAY, false);

        List<DesignatorTier> higher = current().higherTiers();
        int viewBottom = LIST_TOP + viewHeight();
        if (higher.isEmpty()) {
            ctx.drawText(textRenderer, "Highest tier reached.", left, LIST_TOP, GRAY, false);
        }

        // Buttons: placed by the scroll offset and hidden unless fully inside the list area.
        for (int i = 0; i < buyButtons.size(); i++) {
            ButtonWidget button = buyButtons.get(i);
            int rowTop = rowTopOf(higher, i);
            int y = LIST_TOP + scroll.rowY(rowTop) + 2;
            button.setY(y);
            button.visible = y >= LIST_TOP && y + button.getHeight() <= viewBottom;
        }

        ctx.enableScissor(0, LIST_TOP, width, viewBottom);
        for (int i = 0; i < higher.size(); i++) {
            DesignatorTier tier = higher.get(i);
            int rowTop = rowTopOf(higher, i);
            int rowH = rowHeightOf(tier);
            if (!scroll.isVisible(rowTop, rowH)) continue;
            int y = LIST_TOP + scroll.rowY(rowTop);
            String header = tier.displayName() + "   " + tier.capacity() + " probes ("
                + tier.probesPerBand() + " per band)   +1 every "
                + String.format("%.2f", tier.rechargeSecondsPerProbe()) + " s";
            ctx.drawText(textRenderer, textRenderer.trimToWidth(header, 232), left, y, GOLD, false);
            ctx.fill(left, y + rowH - 6, left + 320, y + rowH - 5, 0x33FFFFFF);
            int line = y + textRenderer.fontHeight + 2;
            boolean any = false;
            for (Map.Entry<String, Integer> entry : cumulative(tier).entrySet()) {
                any = true;
                Item item = resolve(entry.getKey());
                String name = item == null ? entry.getKey() : item.getName().getString();
                int have = item == null || client == null || client.player == null ? 0
                    : UpgradeService.count(client.player, item);
                boolean ok = have >= entry.getValue();
                ctx.drawText(textRenderer, (ok ? "[OK] " : "[--] ") + entry.getValue() + " x " + name
                    + "  (have " + have + ")", left + 6, line, ok ? GREEN : RED, false);
                line += textRenderer.fontHeight + 1;
            }
            if (!any) ctx.drawText(textRenderer, "Free", left + 6, line, GREEN, false);
        }
        ctx.disableScissor();

        if (scroll.scrollable()) {
            int trackHeight = viewHeight();
            int thumb = Math.max(12, trackHeight * trackHeight / Math.max(1, trackHeight + scroll.maxOffset()));
            int thumbY = LIST_TOP + (int) ((trackHeight - thumb) * (scroll.offset() / (double) scroll.maxOffset()));
            ctx.fill(width - 8, LIST_TOP, width - 4, viewBottom, 0x55000000);
            ctx.fill(width - 8, thumbY, width - 4, thumbY + thumb, 0xAAFFD34F);
            ctx.drawText(textRenderer, "scroll for more", left, viewBottom - textRenderer.fontHeight, GRAY, false);
        }
        super.render(ctx, mouseX, mouseY, delta);
    }
}
