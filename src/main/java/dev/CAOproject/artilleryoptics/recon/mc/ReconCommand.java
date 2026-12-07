// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * {@code /artilleryoptics recon [status|on|off|reload]}. Registered as its own branch so the M1 command class is not
 * touched; Brigadier merges it into the existing /artilleryoptics root. NOT compiled or tested through Loom yet.
 */
public final class ReconCommand {
    private ReconCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("artilleryoptics")
            .requires(source -> source.hasPermissionLevel(2))
            .then(CommandManager.literal("recon")
                .executes(ReconCommand::status)
                .then(CommandManager.literal("status").executes(ReconCommand::status))
                .then(CommandManager.literal("on").executes(ctx -> set(ctx, true)))
                .then(CommandManager.literal("off").executes(ctx -> set(ctx, false)))
                .then(CommandManager.literal("reload").executes(ReconCommand::reload))));
    }

    private static int status(CommandContext<ServerCommandSource> ctx) {
        say(ctx, "Recon (M3) is " + (ReconConfig.enabled() ? "ENABLED" : "disabled") + "; " + ReconService.pending()
            + " landing(s) waiting for a scan.");
        return 1;
    }

    private static int set(CommandContext<ServerCommandSource> ctx, boolean enabled) {
        ReconConfig.setEnabled(enabled);
        if (!enabled) ReconService.reset();
        say(ctx, "Recon (M3) " + (enabled ? "enabled" : "disabled") + " for this session (the config file is unchanged).");
        return 1;
    }

    private static int reload(CommandContext<ServerCommandSource> ctx) {
        ReconConfig.reload();
        if (!ReconConfig.enabled()) ReconService.reset();
        say(ctx, "Recon (M3) config reloaded: " + (ReconConfig.enabled() ? "enabled" : "disabled") + ".");
        return 1;
    }

    private static void say(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
    }
}
