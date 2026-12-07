// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;

import dev.CAOproject.artilleryoptics.spotter.mc.SpotterService;
import dev.CAOproject.artilleryoptics.spotter.mc.SpotterStack;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * The Spotter. Sneak + use with a Coordinator in the other hand binds it to that Coordinator; use scans the 25 block sphere around you
 * and sends the terrain to it. Everything is decided on the server. NOT compiled or tested through Loom yet.
 */
public final class SpotterItem extends Item {
    public SpotterItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity player)) return TypedActionResult.success(stack, world.isClient);
        ItemStack other = player.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
        String message;
        if (player.isSneaking() && other.getItem() instanceof CoordinatorItem) {
            message = SpotterService.bind(player, stack, other);
        } else {
            message = SpotterService.scan(player, stack);
            if (message.startsWith("Scan sent")) player.getItemCooldownManager().set(this, 100);
        }
        player.sendMessage(Text.literal(message), true);
        return TypedActionResult.success(stack, false);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        String id = SpotterStack.id(stack);
        tooltip.add(Text.literal(id == null ? "No id yet: use it to issue one." : "Spotter " + id).formatted(Formatting.GOLD));
        tooltip.add(Text.literal("Use: scan 25 blocks around you and send it to the bound Coordinator.").formatted(Formatting.DARK_GRAY));
        tooltip.add(Text.literal("Sneak + use with a Coordinator in the other hand: bind (rebinding allowed).").formatted(Formatting.DARK_GRAY));
    }
}
