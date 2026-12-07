// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity.mc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.CannonIdentityRegistry;
import dev.CAOproject.artilleryoptics.identity.LinkState;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * {@code /artilleryoptics identity [list|link]}. Registered as its own branch (Brigadier merges it into the root), so the
 * M1 command class is untouched. No argument: the cannon mount you look at. {@code list}: every saved identity.
 * {@code link}: the held Designator's link against the cannon assembled at its mount now. NOT compiled or tested through Loom yet.
 */
public final class CannonIdentityCommand {
    private CannonIdentityCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("artilleryoptics")
            .requires(source -> source.hasPermissionLevel(2))
            .then(CommandManager.literal("identity")
                .executes(CannonIdentityCommand::here)
                .then(CommandManager.literal("list").executes(CannonIdentityCommand::list))
                .then(CommandManager.literal("link").executes(CannonIdentityCommand::link))));
    }

    private static int here(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return fail(ctx, "Run this as a player and look at a cannon mount.");
        ServerWorld world = player.getServerWorld();
        if (!(player.raycast(8.0, 1.0F, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
            || !(world.getBlockEntity(hit.getBlockPos()) instanceof CannonMountBlockEntity mount)) {
            return fail(ctx, "Look at a cannon mount (within 8 blocks).");
        }
        CannonIdentity identity = CannonIdentityService.observe(world, mount);
        say(ctx, identity == null ? "No assembled big cannon on this mount yet (a disassembly needs a few seconds to be confirmed)."
            : "Cannon identity: " + identity.format());
        return 1;
    }

    private static int list(CommandContext<ServerCommandSource> ctx) {
        var entries = CannonIdentityService.all(ctx.getSource().getServer());
        if (entries.isEmpty()) return say(ctx, "No cannon identities saved yet.");
        for (CannonIdentityRegistry.Entry e : entries) {
            say(ctx, new CannonIdentity(e.dimension(), e.x(), e.y(), e.z(), e.generation()).format()
                + (e.assembled() ? "  assembled" : "  INVALID (disassembled)"));
        }
        return entries.size();
    }

    private static int link(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        ItemStack sight = player == null ? null : SightLink.held(player);
        SightLink.Target target = sight == null ? null : SightLink.read(sight);
        if (target == null) return fail(ctx, "Hold a linked Designator.");
        ServerWorld world = ctx.getSource().getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, target.dimension()));
        if (world == null) return fail(ctx, "The linked dimension is not available.");
        CannonIdentity current = world.isChunkLoaded(target.pos().getX() >> 4, target.pos().getZ() >> 4)
            && world.getBlockEntity(target.pos()) instanceof CannonMountBlockEntity mount
            ? CannonIdentityService.observe(world, mount) : CannonIdentityService.currentIdentity(world, target.pos());
        int linked = SightLink.readGeneration(sight);
        LinkState state = LinkState.of(linked, current == null ? 0 : current.generation());
        say(ctx, "Link generation " + (linked == 0 ? "none" : "G" + linked) + ", cannon now "
            + (current == null ? "none" : current.format()) + ": " + state);
        return 1;
    }

    private static int say(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

    private static int fail(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendError(Text.literal(message));
        return 0;
    }
}
