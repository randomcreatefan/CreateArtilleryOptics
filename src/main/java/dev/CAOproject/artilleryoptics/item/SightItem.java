// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import java.util.List;
import java.util.function.Consumer;

import dev.CAOproject.artilleryoptics.designator.mc.DesignatorStack;
import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.util.Rarity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Handheld artillery sight. Use it on a Create Big Cannons cannon mount to link it, then hold it (either hand)
 * to bring up the sight HUD for that cannon. The HUD and the probe key only work while it is held.
 */
public final class SightItem extends Item {
    /** Set by the client at startup: called when the player sneak-uses the item in the air (opens the upgrade screen). */
    public static volatile Consumer<PlayerEntity> clientSneakUse = player -> { };
    /** Set by the client at startup: called when the player uses the item without sneaking (opens the sight overlay). */
    public static volatile Consumer<PlayerEntity> clientOverlayUse = player -> { };

    public SightItem(Settings settings) {
        super(settings);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return DesignatorStack.tier(stack) == DesignatorTier.MK_VI || super.hasGlint(stack);
    }

    @Override
    public Rarity getRarity(ItemStack stack) {
        return DesignatorStack.tier(stack) == DesignatorTier.MK_VI ? Rarity.EPIC : super.getRarity(stack);
    }

    @Override
    public Text getName(ItemStack stack) {
        return DesignatorStack.tier(stack) == DesignatorTier.MK_VI
            ? Text.translatable("item.artillery_optics.heavens_fury") : super.getName(stack);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user.isSneaking()) {
            if (world.isClient) clientSneakUse.accept(user);
            return TypedActionResult.success(stack, world.isClient);
        }
        // Only the main hand opens the overlay; a Designator in the off hand never does.
        if (hand != Hand.MAIN_HAND) return TypedActionResult.pass(stack);
        if (world.isClient) clientOverlayUse.accept(user);
        return TypedActionResult.success(stack, world.isClient);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        if (!(world.getBlockEntity(pos) instanceof CannonMountBlockEntity)) return ActionResult.PASS;
        if (!world.isClient) {
            SightLink.write(context.getStack(), world.getRegistryKey().getValue(), pos);
            // Record which cannon generation this link was made against (0 when no big cannon is assembled yet).
            CannonIdentity identity = world instanceof ServerWorld serverWorld
                && world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount
                ? CannonIdentityService.observe(serverWorld, mount) : null;
            SightLink.writeGeneration(context.getStack(), identity == null ? 0 : identity.generation());
            PlayerEntity player = context.getPlayer();
            if (player != null) {
                player.sendMessage(Text.literal("Sight linked to cannon mount at "
                    + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                    + (identity == null ? "" : " (" + identity.format() + ")")), true);
            }
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        DesignatorTier tier = DesignatorStack.tier(stack);
        tooltip.add(Text.literal(tier.displayName() + ": " + tier.capacity() + " probes").formatted(Formatting.GOLD));
        tooltip.add(Text.literal("Use: sight overlay (Esc closes). Sneak + use in the air: upgrades.").formatted(Formatting.DARK_GRAY));
        SightLink.Target target = SightLink.read(stack);
        if (target == null) {
            tooltip.add(Text.literal("Not linked. Use on a cannon mount.").formatted(Formatting.GRAY));
        } else {
            tooltip.add(Text.literal("Linked: " + target.pos().getX() + ", " + target.pos().getY() + ", "
                + target.pos().getZ() + " (" + target.dimension() + ")").formatted(Formatting.GRAY));
        }
    }
}
