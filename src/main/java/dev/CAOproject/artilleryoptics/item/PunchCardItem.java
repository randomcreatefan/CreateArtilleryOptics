// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;

import dev.CAOproject.artilleryoptics.coordinator.mc.PunchCardService;
import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.punchcard.PunchCardCodec;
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
 * A punch card: a saved plan (cannon, target point and low or high elevation per entry). With a Coordinator in the other hand,
 * use turns the registered cannons to the plan, and sneak + use records the Coordinator's current aim orders onto a card.
 * It carries no owner or permission: the Coordinator's authorization still applies. Everything is decided on the server.
 * NOT compiled or tested through Loom yet. Game mechanics only.
 */
public final class PunchCardItem extends Item {
    public PunchCardItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity player)) return TypedActionResult.success(stack, world.isClient);
        ItemStack other = player.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
        String message;
        if (other.getItem() instanceof CoordinatorItem) {
            message = player.isSneaking() ? PunchCardService.record(player, stack, other) : PunchCardService.apply(player, stack, other, false);
        } else {
            message = PunchCardService.summary(stack);
        }
        player.sendMessage(Text.literal(message), true);
        return TypedActionResult.success(stack, false);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        if (PunchCardStack.isBlank(stack)) {
            tooltip.add(Text.literal("Blank punch card.").formatted(Formatting.GOLD));
        } else {
            PunchCardCodec.Result r = PunchCardStack.read(stack);
            if (r.ok()) {
                PunchCard c = r.card();
                tooltip.add(Text.literal(c.name() + ": " + c.entries().size() + " cannon(s), " + c.timing()).formatted(Formatting.GOLD));
            } else {
                tooltip.add(Text.literal("Damaged card: " + String.join("; ", r.problems())).formatted(Formatting.RED));
            }
        }
        tooltip.add(Text.literal("Use with a Coordinator in the other hand: turn its registered cannons to the plan (does not fire).").formatted(Formatting.DARK_GRAY));
        tooltip.add(Text.literal("Sneak + use with a Coordinator: record its current aim orders onto this card.").formatted(Formatting.DARK_GRAY));
    }
}
