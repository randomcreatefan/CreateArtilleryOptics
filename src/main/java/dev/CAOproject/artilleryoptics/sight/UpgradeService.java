// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.CAOproject.artilleryoptics.designator.mc.DesignatorConfig;
import dev.CAOproject.artilleryoptics.designator.mc.DesignatorStack;
import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.TierCosts;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Server side of the Designator upgrade menu. The client may only ask to see the screen and to buy a tier; the server
 * recomputes the price from its own config, checks the real inventory, takes the items and sets the tier.
 */
public final class UpgradeService {
    private UpgradeService() {}

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(SightNetworking.OPEN_UPGRADE,
            (server, player, handler, buf, responseSender) -> server.execute(() -> sendInfo(player)));
        ServerPlayNetworking.registerGlobalReceiver(SightNetworking.UPGRADE_BUY,
            (server, player, handler, buf, responseSender) -> {
                int target = buf.readVarInt();
                server.execute(() -> buy(player, target));
            });
    }

    public static void sendInfo(ServerPlayerEntity player) {
        ItemStack stack = SightLink.held(player);
        if (stack == null) return;
        TierCosts costs = DesignatorConfig.costs();
        List<Map<String, Integer>> steps = new ArrayList<>();
        for (DesignatorTier tier : DesignatorTier.values()) steps.add(costs.stepCost(tier).items());
        PacketByteBuf buf = PacketByteBufs.create();
        new UpgradeInfo(DesignatorStack.tier(stack).ordinal(), steps).write(buf);
        ServerPlayNetworking.send(player, SightNetworking.UPGRADE_INFO, buf);
    }

    private static void buy(ServerPlayerEntity player, int targetOrdinal) {
        ItemStack stack = SightLink.held(player);
        if (stack == null) return;
        DesignatorTier[] tiers = DesignatorTier.values();
        if (targetOrdinal < 0 || targetOrdinal >= tiers.length) return;
        DesignatorTier current = DesignatorStack.tier(stack);
        DesignatorTier target = tiers[targetOrdinal];
        if (!target.isUpgradable()) {
            player.sendMessage(Text.literal(target.displayName() + " cannot be bought; it is crafted."), true);
            return;
        }
        if (!target.isHigherThan(current)) {
            player.sendMessage(Text.literal("Already at " + current.displayName() + " or higher."), true);
            return;
        }

        Map<String, Integer> cost = DesignatorConfig.costs().cumulative(current, target).items();
        // Resolve every item first so a typo in the config can never charge for part of an upgrade.
        List<Map.Entry<Item, Integer>> resolved = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : cost.entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            Optional<Item> item = id == null ? Optional.empty() : Registries.ITEM.getOrEmpty(id);
            if (item.isEmpty()) {
                player.sendMessage(Text.literal("Upgrade unavailable: unknown item in config (" + entry.getKey() + ")."), true);
                return;
            }
            if (count(player, item.get()) < entry.getValue()) {
                player.sendMessage(Text.literal("Not enough materials for " + target.displayName() + "."), true);
                sendInfo(player);
                return;
            }
            resolved.add(Map.entry(item.get(), entry.getValue()));
        }
        for (Map.Entry<Item, Integer> entry : resolved) take(player, entry.getKey(), entry.getValue());
        DesignatorStack.setTier(stack, target);
        player.sendMessage(Text.literal("Designator upgraded to " + target.displayName() + " ("
            + target.capacity() + " probes)."), true);
        sendInfo(player);
    }

    /** Total of one item across the whole inventory (main, armor and offhand). Used by both sides. */
    public static int count(PlayerEntity player, Item item) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(item)) total += stack.getCount();
        }
        return total;
    }

    private static void take(PlayerEntity player, Item item, int amount) {
        Inventory inventory = player.getInventory();
        int remaining = amount;
        for (int i = 0; i < inventory.size() && remaining > 0; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isOf(item)) continue;
            int taken = Math.min(stack.getCount(), remaining);
            stack.decrement(taken);
            remaining -= taken;
        }
        inventory.markDirty();
    }
}
