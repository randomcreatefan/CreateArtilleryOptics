// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;
import java.util.function.Consumer;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorService;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorStack;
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
 * The Artillery Coordinator. Use it to open its map; sneak + use with a linked Designator in the
 * other hand registers that Designator's cannon (interim, until the registration screen exists). Everything is decided on the
 * server. NOT compiled or tested through Loom yet.
 */
public final class CoordinatorItem extends Item {
    /** Set by the client at startup: called when the player uses the Coordinator without registering a Designator (asks the server for the map). */
    public static volatile Consumer<PlayerEntity> clientMapUse = player -> { };

    public CoordinatorItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        ItemStack other = user.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
        boolean registering = user.isSneaking() && other.getItem() instanceof SightItem;
        if (world.isClient) {
            // Plain use opens the map: the server issues the id, checks access and sends the data.
            if (!registering) clientMapUse.accept(user);
            return TypedActionResult.success(stack, true);
        }
        if (registering && user instanceof ServerPlayerEntity player) {
            CoordinatorService.Resolved resolved = CoordinatorService.resolve(player, stack);
            if (resolved.note() != null) player.sendMessage(Text.literal(resolved.note()), false);
            player.sendMessage(Text.literal(CoordinatorService.add(player, resolved.coordinator(), other)), true);
        }
        return TypedActionResult.success(stack, false);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        String id = CoordinatorStack.id(stack);
        tooltip.add(Text.literal(id == null ? "No id yet: use it to issue one." : "Coordinator " + id).formatted(Formatting.GOLD));
        tooltip.add(Text.literal("Use: open the map. Sneak + use with a linked Designator in the other hand: register its cannon.").formatted(Formatting.DARK_GRAY));
    }
}
