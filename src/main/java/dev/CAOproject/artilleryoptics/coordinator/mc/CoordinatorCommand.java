// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.CAOproject.artilleryoptics.item.PunchCardStack;
import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.punchcard.PunchCardCodec;
import dev.CAOproject.artilleryoptics.punchcard.PunchCardFiles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.CAOproject.artilleryoptics.coordinator.CannonState;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.PendingAccepts;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.coordinator.CoordinatorRegistry;
import dev.CAOproject.artilleryoptics.history.Comparison;
import dev.CAOproject.artilleryoptics.history.HistoryCell;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.mc.HistoryStore;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService;
import dev.CAOproject.artilleryoptics.item.ArtilleryOpticsItems;
import dev.CAOproject.artilleryoptics.spotter.DeploymentMarker;
import dev.CAOproject.artilleryoptics.spotter.SpotterLog;
import dev.CAOproject.artilleryoptics.spotter.SpotterObservation;
import dev.CAOproject.artilleryoptics.spotter.mc.SpotterStore;
import dev.CAOproject.artilleryoptics.util.CoordFormat;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

/**
 * {@code /artilleryoptics coordinator [list|authorize <player>|revoke <player>|remove <number>]}, for the Coordinator held in
 * either hand. Open to every player: access is checked against the owner, the authorization list and operator status, not
 * against a permission level. This is the interim interface until the registration screen (insert slot + ADD) exists.
 * NOT compiled or tested through Loom yet; the rules are unit-tested in CoordinatorRegistry.
 */
public final class CoordinatorCommand {
    private CoordinatorCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("artilleryoptics")
            .then(CommandManager.literal("coordinator")
                .executes(CoordinatorCommand::list)
                .then(CommandManager.literal("list").executes(CoordinatorCommand::list))
                .then(CommandManager.literal("authorize")
                    .then(CommandManager.argument("player", EntityArgumentType.player()).executes(ctx -> authorize(ctx, true))))
                .then(CommandManager.literal("revoke")
                    .then(CommandManager.argument("player", EntityArgumentType.player()).executes(ctx -> authorize(ctx, false))))
                .then(CommandManager.literal("history")
                    .executes(CoordinatorCommand::historyCells)
                    .then(CommandManager.argument("cellX", IntegerArgumentType.integer())
                        .then(CommandManager.argument("cellZ", IntegerArgumentType.integer())
                            .executes(CoordinatorCommand::historyVersions)
                            .then(CommandManager.argument("newer", IntegerArgumentType.integer(1))
                                .then(CommandManager.argument("older", IntegerArgumentType.integer(1))
                                    .executes(CoordinatorCommand::historyCompare))))))
                .then(CommandManager.literal("spotters").executes(CoordinatorCommand::spotters))
                .then(CommandManager.literal("observations").executes(CoordinatorCommand::observations))
                .then(CommandManager.literal("markers")
                    .executes(CoordinatorCommand::markers)
                    .then(CommandManager.literal("clear")
                        .executes(ctx -> clearMarkers(ctx, 0))
                        .then(CommandManager.argument("number", IntegerArgumentType.integer(1)).executes(ctx -> clearMarkers(ctx, IntegerArgumentType.getInteger(ctx, "number"))))))
                .then(CommandManager.literal("aim")
                    .then(CommandManager.literal("status").executes(CoordinatorCommand::aimStatus))
                    .then(CommandManager.literal("stop")
                        .then(CommandManager.argument("number", IntegerArgumentType.integer(1)).executes(CoordinatorCommand::aimStop)))
                    .then(CommandManager.argument("number", IntegerArgumentType.integer(1))
                        .then(CommandManager.argument("x", DoubleArgumentType.doubleArg())
                            .then(CommandManager.argument("y", DoubleArgumentType.doubleArg())
                                .then(CommandManager.argument("z", DoubleArgumentType.doubleArg())
                                    .executes(ctx -> aim(ctx, false))
                                    .then(CommandManager.literal("high").executes(ctx -> aim(ctx, true)))
                                    .then(CommandManager.literal("fire")
                                        .then(CommandManager.literal("confirm").executes(ctx -> aimFire(ctx)))))))))
                .then(CommandManager.literal("volley")
                    .then(CommandManager.literal("stop").executes(CoordinatorCommand::volleyStop))
                    .then(CommandManager.literal("stopall").requires(source -> source.hasPermissionLevel(2))
                        .executes(ctx -> say(ctx, "Volleys stopped: " + VolleyService.stopAll() + ".")))
                    .then(volleyBranch("simultaneous", PunchCard.Timing.SIMULTANEOUS_FIRE))
                    .then(volleyBranch("impact", PunchCard.Timing.SYNCHRONIZED_IMPACT)))
                .then(CommandManager.literal("target")
                    .then(CommandManager.argument("number", IntegerArgumentType.integer(1))
                        .then(CommandManager.argument("coords", StringArgumentType.greedyString()).executes(CoordinatorCommand::designate))))
                .then(CommandManager.literal("fire")
                    .then(CommandManager.argument("number", IntegerArgumentType.integer(1))
                        .then(CommandManager.literal("confirm").executes(CoordinatorCommand::fireNow))))
                .then(CommandManager.literal("card")
                    .then(CommandManager.literal("list").executes(CoordinatorCommand::cardList))
                    .then(CommandManager.literal("export").executes(CoordinatorCommand::cardExport))
                    .then(CommandManager.literal("import")
                        .then(CommandManager.argument("file", StringArgumentType.word()).executes(CoordinatorCommand::cardImport)))
                    .then(CommandManager.literal("fire")
                        .then(CommandManager.literal("confirm").executes(CoordinatorCommand::cardFire))))
                .then(CommandManager.literal("remove")
                    .then(CommandManager.argument("number", IntegerArgumentType.integer(1)).executes(CoordinatorCommand::remove)))));
    }

    /** {@code volley <mode> <x> <z> <numbers...> confirm}, for example {@code volley impact 120 -40 1 2 3 confirm}. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> volleyBranch(String name, PunchCard.Timing timing) {
        return CommandManager.literal(name)
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                    .then(CommandManager.argument("cannons", StringArgumentType.greedyString()).executes(ctx -> volley(ctx, timing)))));
    }

    private static int volley(CommandContext<ServerCommandSource> ctx, PunchCard.Timing timing) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        String[] parts = StringArgumentType.getString(ctx, "cannons").trim().split("\\s+");
        if (parts.length < 2 || !parts[parts.length - 1].equals("confirm")) return say(ctx, "Give cannon numbers, then confirm.");
        List<CoordinatorService.View> views = CoordinatorService.views(player.getServer(), coordinator);
        List<CannonIdentity> cannons = new java.util.ArrayList<>();
        for (int i = 0; i < parts.length - 1; i++) {
            int number;
            try {
                number = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                return say(ctx, "Not a cannon number: " + parts[i]);
            }
            if (number < 1 || number > views.size()) return say(ctx, "No registration number " + number + ".");
            cannons.add(views.get(number - 1).registration().cannon());
        }
        if (new java.util.HashSet<>(cannons).size() != cannons.size()) return say(ctx, "A cannon is listed twice.");
        String coords = IntegerArgumentType.getInteger(ctx, "x") + " " + IntegerArgumentType.getInteger(ctx, "z");
        return say(ctx, VolleyService.start(player, coordinator, cannons, coords, timing));
    }

    private static int volleyStop(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        return say(ctx, VolleyService.stop(coordinator.id()) ? "Volley stopped." : "No volley running.");
    }

    private static ItemStack held(ServerPlayerEntity player) {
        ItemStack main = player.getStackInHand(Hand.MAIN_HAND);
        if (main.isOf(ArtilleryOpticsItems.COORDINATOR)) return main;
        ItemStack off = player.getStackInHand(Hand.OFF_HAND);
        return off.isOf(ArtilleryOpticsItems.COORDINATOR) ? off : null;
    }

    /** The held Coordinator, resolved; null (after telling the player) when there is none or the player may not use it. */
    private static Coordinator target(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player) {
        ItemStack stack = held(player);
        if (stack == null) {
            ctx.getSource().sendError(Text.literal("Hold a Coordinator."));
            return null;
        }
        CoordinatorService.Resolved resolved = CoordinatorService.resolve(player, stack);
        if (resolved.note() != null) player.sendMessage(Text.literal(resolved.note()), false);
        Coordinator coordinator = resolved.coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) {
            ctx.getSource().sendError(Text.literal("You are not authorized on " + coordinator.id() + "."));
            return null;
        }
        return coordinator;
    }

    private static int list(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        List<CoordinatorService.View> views = CoordinatorService.views(player.getServer(), coordinator);
        say(ctx, coordinator.id() + ": " + views.size() + " cannon(s), " + coordinator.authorized().size() + " authorized player(s) besides the owner.");
        for (CoordinatorService.View view : views) {
            say(ctx, (view.index() + 1) + ". " + view.registration().cannon().format() + "  " + view.state()
                + (view.stale() ? " (UNAVAILABLE now, last known; STALE since tick " + view.registration().lastKnownTick() + ")" : ""));
        }
        return views.size();
    }

    private static int authorize(CommandContext<ServerCommandSource> ctx, boolean grant) throws CommandSyntaxException {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        ServerPlayerEntity other = EntityArgumentType.getPlayer(ctx, "player");
        CoordinatorRegistry registry = CoordinatorStore.get(player.getServer()).registry();
        boolean done = grant ? registry.grant(coordinator.id(), player.getUuid(), CoordinatorService.operator(player), other.getUuid())
            : registry.revoke(coordinator.id(), player.getUuid(), CoordinatorService.operator(player), other.getUuid());
        if (!done) {
            ctx.getSource().sendError(Text.literal(registry.canManage(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))
                ? "Nothing changed (already so, or that is the owner)." : "Only the owner grants or revokes."));
            return 0;
        }
        CoordinatorStore.get(player.getServer()).markDirty();
        say(ctx, (grant ? "Authorized " : "Revoked ") + other.getName().getString() + " on " + coordinator.id() + ".");
        return 1;
    }

    private static int remove(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        int number = IntegerArgumentType.getInteger(ctx, "number");
        CoordinatorStore store = CoordinatorStore.get(player.getServer());
        if (!store.registry().remove(coordinator.id(), number - 1)) {
            ctx.getSource().sendError(Text.literal("No registration number " + number + "."));
            return 0;
        }
        store.markDirty();
        say(ctx, "Removed registration " + number + " from " + coordinator.id() + ".");
        return 1;
    }

    private static String cellLabel(int cellX, int cellZ) {
        // World cells are 100 x 100 blocks; the label is the cell's low corner, M for minus.
        return "cell " + cellX + "," + cellZ + " (X " + CoordFormat.of(cellX * 100.0) + " Z " + CoordFormat.of(cellZ * 100.0) + ")";
    }

    private static int historyCells(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        IntelligenceHistory history = HistoryStore.get(player.getServer()).existing(HistoryStore.key(coordinator.id(), CannonIdentityService.dimensionOf(player.getServerWorld())));
        if (history == null || history.cells().isEmpty()) {
            say(ctx, coordinator.id() + " has no intelligence history for this dimension yet (probe observations need reconnaissance enabled and the cannon registered).");
            return 0;
        }
        for (HistoryCell cell : history.cells()) {
            HistoryCell.Version latest = cell.latestVersion();
            say(ctx, cellLabel(cell.cellX(), cell.cellZ()) + ": " + cell.versions().size() + " version(s), latest v" + latest.number()
                + " at tick " + latest.tick() + " (" + latest.provenance() + (latest.discrepancy() ? ", DISCREPANCY" : "") + "), confirmed "
                + latest.corroborations() + "x");
        }
        return history.cells().size();
    }

    private static int historyVersions(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        int cx = IntegerArgumentType.getInteger(ctx, "cellX");
        int cz = IntegerArgumentType.getInteger(ctx, "cellZ");
        IntelligenceHistory history = HistoryStore.get(player.getServer()).existing(HistoryStore.key(coordinator.id(), CannonIdentityService.dimensionOf(player.getServerWorld())));
        HistoryCell cell = history == null ? null : history.cell(cx, cz);
        if (cell == null) {
            ctx.getSource().sendError(Text.literal("No history for " + cellLabel(cx, cz) + "."));
            return 0;
        }
        say(ctx, cellLabel(cx, cz) + ", retained versions (oldest first):");
        for (HistoryCell.Version v : cell.versions()) {
            say(ctx, "v" + v.number() + " tick " + v.tick() + " " + v.provenance() + " [" + v.source() + "]  changed " + v.changedColumns()
                + ", refined " + v.refinedColumns() + (v.discrepancy() ? ", DISCREPANCY" : "") + ", confirmed " + v.corroborations() + "x"
                + (v.corroborations() > 0 ? " (last tick " + v.lastConfirmedTick() + ")" : ""));
        }
        return cell.versions().size();
    }

    private static int historyCompare(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        int cx = IntegerArgumentType.getInteger(ctx, "cellX");
        int cz = IntegerArgumentType.getInteger(ctx, "cellZ");
        int newer = IntegerArgumentType.getInteger(ctx, "newer");
        int older = IntegerArgumentType.getInteger(ctx, "older");
        IntelligenceHistory history = HistoryStore.get(player.getServer()).existing(HistoryStore.key(coordinator.id(), CannonIdentityService.dimensionOf(player.getServerWorld())));
        Comparison c = history == null ? null : history.compare(cx, cz, newer, older);
        if (c == null) {
            ctx.getSource().sendError(Text.literal("Cannot compare v" + newer + " with v" + older + " of " + cellLabel(cx, cz) + " (not retained)."));
            return 0;
        }
        say(ctx, cellLabel(cx, cz) + ": v" + c.newerVersion() + " (tick " + c.newerTick() + ") against v" + c.olderVersion() + " (tick " + c.olderTick() + "): "
            + c.unchanged() + " columns unchanged, " + c.changed() + " changed since, " + c.refined() + " better known.");
        for (Comparison.ChangedColumn col : c.samples()) {
            say(ctx, "  column " + (cx * 100 + col.localX()) + "," + (cz * 100 + col.localZ()) + ": surface y " + col.olderY() + " -> " + col.newerY());
        }
        return 1;
    }

    private static String who(ServerPlayerEntity viewer, java.util.UUID uuid) {
        ServerPlayerEntity online = viewer.getServer().getPlayerManager().getPlayer(uuid);
        return online != null ? online.getName().getString() : uuid.toString().substring(0, 8);
    }

    private static int spotters(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        say(ctx, coordinator.id() + ": " + coordinator.spotters().size() + " Spotter(s) bound" + (coordinator.spotters().isEmpty() ? "." : ": " + String.join(", ", coordinator.spotters())));
        return coordinator.spotters().size();
    }

    private static int observations(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        SpotterLog log = SpotterStore.get(player.getServer()).existing(coordinator.id());
        List<SpotterObservation> all = log == null ? List.of() : log.observations();
        if (all.isEmpty()) return say(ctx, coordinator.id() + " has no Spotter observations yet.");
        say(ctx, coordinator.id() + ": " + all.size() + " Spotter observation(s) kept (200 max); the latest 10:");
        for (int i = Math.max(0, all.size() - 10); i < all.size(); i++) {
            SpotterObservation o = all.get(i);
            say(ctx, "spotter " + o.spotterId() + " by " + who(player, o.player()) + " tick " + o.tick() + " " + o.dimension() + " at "
                + CoordFormat.of(o.x()) + "," + CoordFormat.of(o.y()) + "," + CoordFormat.of(o.z()) + ": " + o.surfaceBlocks() + " surface, coverage "
                + Math.round(o.confidence() * 100.0) + "%");
        }
        return all.size();
    }

    private static int markers(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        SpotterLog log = SpotterStore.get(player.getServer()).existing(coordinator.id());
        long now = System.currentTimeMillis();
        List<DeploymentMarker> active = log == null ? List.of() : log.activeMarkers(now);
        if (active.isEmpty()) return say(ctx, coordinator.id() + " has no active deployment markers.");
        for (int i = 0; i < active.size(); i++) {
            DeploymentMarker m = active.get(i);
            long left = Math.max(0, (SpotterLog.MARKER_LIFETIME_MILLIS - (now - m.wallMillis())) / 60_000L);
            say(ctx, (i + 1) + ". " + who(player, m.player()) + " " + m.dimension() + " " + CoordFormat.of(m.x()) + "," + CoordFormat.of(m.y()) + ","
                + CoordFormat.of(m.z()) + " (spotter " + m.spotterId() + "), " + left + " min left");
        }
        return active.size();
    }

    /** {@code number} 0 clears every marker, otherwise the marker with that number from {@code markers}. Observations and intelligence are never touched. */
    private static int clearMarkers(CommandContext<ServerCommandSource> ctx, int number) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        SpotterStore store = SpotterStore.get(player.getServer());
        SpotterLog log = store.existing(coordinator.id());
        if (log == null) return say(ctx, "Nothing to clear.");
        if (number == 0) {
            say(ctx, "Cleared " + log.clearAllMarkers() + " marker(s). The observations and the map intelligence are kept.");
        } else if (!log.clearMarker(number - 1, System.currentTimeMillis())) {
            ctx.getSource().sendError(Text.literal("No marker number " + number + "."));
            return 0;
        } else {
            say(ctx, "Cleared marker " + number + ". The observation and the map intelligence are kept.");
        }
        store.markDirty();
        return 1;
    }

    /** The registered cannon with this list number, if it is loaded and valid; otherwise tells the player why not and returns null. */
    private static CannonIdentity registered(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, Coordinator coordinator) {
        int number = IntegerArgumentType.getInteger(ctx, "number");
        List<CoordinatorService.View> views = CoordinatorService.views(player.getServer(), coordinator);
        if (number > views.size()) {
            ctx.getSource().sendError(Text.literal("No registration number " + number + "."));
            return null;
        }
        CoordinatorService.View view = views.get(number - 1);
        if (view.stale() || view.state() == CannonState.INVALID) {
            ctx.getSource().sendError(Text.literal("That cannon is not loaded or its identity is invalid."));
            return null;
        }
        return view.registration().cannon();
    }

    /** {@code coordinator aim <number> <x> <y> <z> [high]}: turn that registered cannon to the firing position for the target. */
    private static int aim(CommandContext<ServerCommandSource> ctx, boolean high) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        CannonIdentity cannon = registered(ctx, player, coordinator);
        if (cannon == null) return 0;
        return say(ctx, RotationService.order(player, coordinator, cannon, DoubleArgumentType.getDouble(ctx, "x"),
            DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z"), high));
    }

    /** {@code coordinator aim <number> <x> <y> <z> fire confirm}: turn to the firing position, then fire once in position. */
    private static int aimFire(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        CannonIdentity cannon = registered(ctx, player, coordinator);
        if (cannon == null) return 0;
        return say(ctx, RotationService.order(player, coordinator, cannon, DoubleArgumentType.getDouble(ctx, "x"),
            DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z"), false, true));
    }

    /**
     * {@code coordinator target <number> <x z | x y z>}: surface height from recorded terrain, arc chosen by clearance, then turn.
     * Never fires. An arc through light cover turns nothing on the first send: the same command again (within 30 seconds) accepts it.
     */
    private static int designate(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        CannonIdentity cannon = registered(ctx, player, coordinator);
        if (cannon == null) return 0;
        TargetService.Plan plan = TargetService.plan(player.getServer(), coordinator, cannon, StringArgumentType.getString(ctx, "coords"));
        say(ctx, plan.message());
        if (!plan.ok()) return 0;
        if (plan.minorObstructions() > 0 && !PendingAccepts.accept(coverKey(cannon, plan), player.getServer().getTicks())) {
            return say(ctx, "Light cover on the arc: send the same target command again to accept it.");
        }
        return say(ctx, RotationService.order(player, coordinator, cannon, plan.x(), plan.y(), plan.z(), plan.high()));
    }

    /** What one accepted cover designation is: this cannon, this point, this arc. */
    private static String coverKey(CannonIdentity cannon, TargetService.Plan plan) {
        return cannon.format() + " -> " + plan.x() + " " + plan.y() + " " + plan.z() + " " + plan.high();
    }

    /** {@code coordinator fire <number> confirm}: fire that registered cannon now, where it points. */
    private static int fireNow(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        CannonIdentity cannon = registered(ctx, player, coordinator);
        if (cannon == null) return 0;
        MinecraftServer server = player.getServer();
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return say(ctx, "The cannon is not loaded.");
        }
        String why = RemoteFire.press(world, mount);
        return say(ctx, why == null ? cannon.format() + " fired." : "Not fired: " + why);
    }

    private static PunchCardFiles cardFiles() {
        return new PunchCardFiles(FabricLoader.getInstance().getConfigDir().resolve("artillery_optics").resolve("punch_cards"));
    }

    /** The punch card in either hand, or null. */
    private static ItemStack heldCard(ServerPlayerEntity player) {
        ItemStack main = player.getStackInHand(Hand.MAIN_HAND);
        if (main.isOf(ArtilleryOpticsItems.PUNCH_CARD)) return main;
        ItemStack off = player.getStackInHand(Hand.OFF_HAND);
        return off.isOf(ArtilleryOpticsItems.PUNCH_CARD) ? off : null;
    }

    private static int cardList(CommandContext<ServerCommandSource> ctx) {
        try {
            List<String> names = cardFiles().list();
            return say(ctx, names.isEmpty() ? "No punch card files yet (config/artillery_optics/punch_cards)." : "Punch card files: " + String.join(", ", names));
        } catch (java.io.IOException e) {
            return say(ctx, "Could not read the punch card folder: " + e.getMessage());
        }
    }

    /** {@code coordinator card import <file>}: copy a card file onto the punch card you hold (it replaces what the card held). */
    private static int cardImport(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ItemStack card = heldCard(player);
        if (card == null) return say(ctx, "Hold a punch card.");
        String file = StringArgumentType.getString(ctx, "file");
        if (!file.endsWith(PunchCardFiles.EXTENSION)) file += PunchCardFiles.EXTENSION;
        try {
            PunchCardCodec.Result r = cardFiles().load(file);
            if (!r.ok()) return say(ctx, "Not imported: " + String.join("; ", r.problems()) + ".");
            String why = PunchCardStack.write(card, r.card());
            return say(ctx, why != null ? "Not imported: " + why : "Imported \"" + r.card().name() + "\" (" + r.card().entries().size() + " cannon(s)) onto the card.");
        } catch (java.io.IOException e) {
            return say(ctx, "Could not read that file: " + e.getMessage());
        }
    }

    /** {@code coordinator card export}: save the punch card you hold as a file (never overwrites an existing one). */
    private static int cardExport(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ItemStack card = heldCard(player);
        if (card == null) return say(ctx, "Hold a punch card.");
        PunchCardCodec.Result r = PunchCardStack.read(card);
        if (!r.ok()) return say(ctx, "Not exported: " + String.join("; ", r.problems()) + ".");
        try {
            return say(ctx, "Saved as " + cardFiles().save(r.card()) + " in config/artillery_optics/punch_cards.");
        } catch (java.io.IOException e) {
            return say(ctx, "Could not save the card: " + e.getMessage());
        }
    }

    /** {@code coordinator card fire confirm}: use the held card on the held Coordinator, and each ordered cannon fires once in position. */
    private static int cardFire(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        ItemStack card = heldCard(player);
        ItemStack coordinatorStack = held(player);
        if (card == null || coordinatorStack == null) return say(ctx, "Hold a punch card and a Coordinator (one in each hand).");
        return say(ctx, PunchCardService.apply(player, card, coordinatorStack, true));
    }

    private static int aimStop(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        Coordinator coordinator = target(ctx, player);
        if (coordinator == null) return 0;
        CannonIdentity cannon = registered(ctx, player, coordinator);
        if (cannon == null) return 0;
        return say(ctx, RotationService.cancel(cannon) ? "Order stopped; the cannon stays where it is." : "No order on that cannon.");
    }

    private static int aimStatus(CommandContext<ServerCommandSource> ctx) {
        List<String> orders = RotationService.describe();
        if (orders.isEmpty()) return say(ctx, "No rotation orders.");
        for (String line : orders) say(ctx, line);
        return orders.size();
    }

    private static int say(CommandContext<ServerCommandSource> ctx, String message) {
        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
        return 1;
    }
}
