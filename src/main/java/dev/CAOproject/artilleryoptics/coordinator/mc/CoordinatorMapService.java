// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.bands.BandPlanner;
import dev.CAOproject.artilleryoptics.bands.TerrainReference;
import dev.CAOproject.artilleryoptics.coordinator.CannonState;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.history.HistoryCell;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.mc.HistoryStore;
import dev.CAOproject.artilleryoptics.hud.SliceGeometry;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService;
import dev.CAOproject.artilleryoptics.integration.TerrainSampler;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.item.ArtilleryOpticsItems;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.spotter.DeploymentMarker;
import dev.CAOproject.artilleryoptics.spotter.SpotterLog;
import dev.CAOproject.artilleryoptics.spotter.mc.SpotterStore;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Server side of the Coordinator map (M7): answers the client's open/refresh request with a {@link MapData} for the dimension
 * the player is in. The player must hold the Coordinator and be authorized on it; nothing here loads chunks. NOT compiled or
 * tested through Loom yet.
 */
public final class CoordinatorMapService {
    /** Total column pairs sent per packet: keeps the packet well under the custom payload limit; the least recently touched cells are left out first. */
    private static final int MAX_TOTAL_PAIRS = 120_000;

    private CoordinatorMapService() {}

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.OPEN_MAP,
            (server, player, handler, buf, responseSender) -> server.execute(() -> open(player)));
        ServerPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.TARGET_PICK, (server, player, handler, buf, responseSender) -> {
            int x = buf.readInt();
            int z = buf.readInt();
            server.execute(() -> pick(player, x, z));
        });
        ServerPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.VOLLEY_REQUEST, (server, player, handler, buf, responseSender) -> {
            byte action = buf.readByte();
            List<int[]> cannons = new ArrayList<>();
            int tx = 0;
            int tz = 0;
            if (action != CoordinatorNetworking.VOLLEY_STOP) {
                int count = Math.min(buf.readVarInt(), CoordinatorNetworking.MAX_VOLLEY_CANNONS);
                for (int i = 0; i < count; i++) cannons.add(new int[] {buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()});
                tx = buf.readInt();
                tz = buf.readInt();
            }
            int fx = tx;
            int fz = tz;
            server.execute(() -> reply(player, volley(player, action, cannons, fx, fz)));
        });
        ServerPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.ORDER_STATUS_REQUEST,
            (server, player, handler, buf, responseSender) -> server.execute(() -> sendOrderStatus(player)));
        ServerPlayNetworking.registerGlobalReceiver(CoordinatorNetworking.FIRE_REQUEST, (server, player, handler, buf, responseSender) -> {
            byte mode = buf.readByte();
            int cx = buf.readInt();
            int cy = buf.readInt();
            int cz = buf.readInt();
            int generation = buf.readVarInt();
            int tx = mode == CoordinatorNetworking.FIRE_AT_PICK ? buf.readInt() : 0;
            int tz = mode == CoordinatorNetworking.FIRE_AT_PICK ? buf.readInt() : 0;
            boolean coverAccepted = buf.readBoolean();
            server.execute(() -> reply(player, fire(player, mode, cx, cy, cz, generation, tx, tz, coverAccepted)));
        });
    }

    /**
     * The map's volley controls: the same VolleyService as the commands, so the same rules (a cannon listed once, readiness, the
     * abort policy, one volley per Coordinator). Each listed cannon must be registered on the held Coordinator with that
     * generation, loaded and not INVALID; any that is not stops the request before anything is ordered. Returns the line to show.
     */
    private static String volley(ServerPlayerEntity player, byte action, List<int[]> wanted, int tx, int tz) {
        ItemStack stack = heldCoordinator(player);
        if (stack == null) return "Hold the Coordinator to fire.";
        Coordinator coordinator = CoordinatorService.resolve(player, stack).coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) {
            return "You are not authorized on " + coordinator.id() + ".";
        }
        if (action == CoordinatorNetworking.VOLLEY_STOP) return VolleyService.stop(coordinator.id()) ? "Volley stopped." : "No volley running.";
        if (action != CoordinatorNetworking.VOLLEY_SIMULTANEOUS && action != CoordinatorNetworking.VOLLEY_IMPACT) return "Unknown volley request.";
        if (wanted.isEmpty()) return "Select at least one cannon.";
        String dimension = CannonIdentityService.dimensionOf(player.getServerWorld());
        List<CoordinatorService.View> views = CoordinatorService.views(player.getServer(), coordinator);
        List<CannonIdentity> cannons = new ArrayList<>();
        for (int[] w : wanted) {
            CannonIdentity found = null;
            for (CoordinatorService.View view : views) {
                CannonIdentity c = view.registration().cannon();
                if (!c.dimension().equals(dimension) || c.x() != w[0] || c.y() != w[1] || c.z() != w[2] || c.generation() != w[3]) continue;
                if (view.stale()) return c.format() + " is not loaded (last known position only).";
                if (view.state() == CannonState.INVALID) return c.format() + "'s identity is no longer valid.";
                found = c;
                break;
            }
            if (found == null) return "A selected cannon is not registered on this Coordinator.";
            if (cannons.contains(found)) return "A cannon is listed twice.";
            cannons.add(found);
        }
        dev.CAOproject.artilleryoptics.punchcard.PunchCard.Timing timing = action == CoordinatorNetworking.VOLLEY_IMPACT
            ? dev.CAOproject.artilleryoptics.punchcard.PunchCard.Timing.SYNCHRONIZED_IMPACT
            : dev.CAOproject.artilleryoptics.punchcard.PunchCard.Timing.SIMULTANEOUS_FIRE;
        return VolleyService.start(player, coordinator, cannons, tx + " " + tz, timing);
    }

    /** The orders running on this Coordinator's cannons in the player's dimension. Cheap: no chunk is touched. */
    private static void sendOrderStatus(ServerPlayerEntity player) {
        ItemStack stack = heldCoordinator(player);
        if (stack == null) return;
        Coordinator coordinator = CoordinatorService.resolve(player, stack).coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) return;
        String dimension = CannonIdentityService.dimensionOf(player.getServerWorld());
        List<OrderStatus> list = new ArrayList<>();
        for (CoordinatorService.View view : CoordinatorService.views(player.getServer(), coordinator)) {
            CannonIdentity c = view.registration().cannon();
            if (!c.dimension().equals(dimension)) continue;
            OrderStatus status = RotationService.statusOf(c);
            if (status != null) list.add(status);
        }
        PacketByteBuf out = PacketByteBufs.create();
        OrderStatus.write(out, list);
        ServerPlayNetworking.send(player, CoordinatorNetworking.ORDER_STATUS, out);
    }

    private static void reply(ServerPlayerEntity player, String text) {
        PacketByteBuf out = PacketByteBufs.create();
        out.writeString(text.length() > 240 ? text.substring(0, 240) : text, 256);
        ServerPlayNetworking.send(player, CoordinatorNetworking.FIRE_RESULT, out);
    }

    /**
     * The map's FIRE button. Same rules as the commands: held Coordinator, authorized, the cannon registered on it and valid and
     * loaded, and CBC's own checks decide whether the shot happens. FIRE_AT_PICK plans the picked column the way the target command
     * does (ground height, clearance, arc choice), turns the cannon and fires once it is in position — but the first request whose
     * arc runs through light cover is refused with {@link CoordinatorNetworking#COVER_PROMPT} and only the repeated click (with
     * {@code coverAccepted}) orders it. Returns the line to show.
     */
    private static String fire(ServerPlayerEntity player, byte mode, int cx, int cy, int cz, int generation, int tx, int tz, boolean coverAccepted) {
        ItemStack stack = heldCoordinator(player);
        if (stack == null) return "Hold the Coordinator to fire.";
        Coordinator coordinator = CoordinatorService.resolve(player, stack).coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) {
            return "You are not authorized on " + coordinator.id() + ".";
        }
        String dimension = CannonIdentityService.dimensionOf(player.getServerWorld());
        CannonIdentity cannon = null;
        for (CoordinatorService.View view : CoordinatorService.views(player.getServer(), coordinator)) {
            CannonIdentity c = view.registration().cannon();
            if (!c.dimension().equals(dimension) || c.x() != cx || c.y() != cy || c.z() != cz || c.generation() != generation) continue;
            if (view.stale()) return "That cannon is not loaded (last known position only).";
            if (view.state() == CannonState.INVALID) return "That cannon's identity is no longer valid.";
            cannon = c;
            break;
        }
        if (cannon == null) return "That cannon is not registered on this Coordinator.";
        if (mode == CoordinatorNetworking.FIRE_NOW) return RemoteFire.pressIdentity(player.getServer(), cannon);
        if (mode != CoordinatorNetworking.FIRE_AT_PICK) return "Unknown fire request.";
        TargetService.Plan plan = TargetService.plan(player.getServer(), coordinator, cannon, tx + " " + tz);
        if (!plan.ok()) return "Not fired: " + plan.message();
        if (plan.minorObstructions() > 0 && !coverAccepted) {
            return CoordinatorNetworking.COVER_PROMPT + " (" + plan.minorObstructions() + " light obstruction(s) on the "
                + (plan.high() ? "HIGH" : "LOW") + " arc): press AIM + FIRE again to fire anyway.";
        }
        return RotationService.order(player, coordinator, cannon, plan.x(), plan.y(), plan.z(), plan.high(), true);
    }

    private static ItemStack heldCoordinator(ServerPlayerEntity player) {
        ItemStack main = player.getStackInHand(Hand.MAIN_HAND);
        if (main.isOf(ArtilleryOpticsItems.COORDINATOR)) return main;
        ItemStack off = player.getStackInHand(Hand.OFF_HAND);
        return off.isOf(ArtilleryOpticsItems.COORDINATOR) ? off : null;
    }

    private static void open(ServerPlayerEntity player) {
        ItemStack stack = heldCoordinator(player);
        if (stack == null) return;
        CoordinatorService.Resolved resolved = CoordinatorService.resolve(player, stack);
        if (resolved.note() != null) player.sendMessage(Text.literal(resolved.note()), false);
        Coordinator coordinator = resolved.coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) {
            player.sendMessage(Text.literal("You are not authorized on " + coordinator.id() + "."), true);
            return;
        }
        PacketByteBuf buf = PacketByteBufs.create();
        build(player, coordinator).write(buf);
        ServerPlayNetworking.send(player, CoordinatorNetworking.MAP_DATA, buf);
    }

    /** Reports, per registered cannon in this dimension, what designating that column would give. */
    private static void pick(ServerPlayerEntity player, int x, int z) {
        ItemStack stack = heldCoordinator(player);
        if (stack == null) return;
        Coordinator coordinator = CoordinatorService.resolve(player, stack).coordinator();
        if (!CoordinatorStore.get(player.getServer()).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) return;
        String dimension = CannonIdentityService.dimensionOf(player.getServerWorld());
        player.sendMessage(Text.literal("Target " + x + " " + z + " (turn with: /artilleryoptics coordinator target <number> " + x + " " + z + ")"), false);
        for (CoordinatorService.View view : CoordinatorService.views(player.getServer(), coordinator)) {
            CannonIdentity c = view.registration().cannon();
            if (!c.dimension().equals(dimension) || view.stale() || view.state() == CannonState.INVALID) continue;
            TargetService.Plan plan = TargetService.plan(player.getServer(), coordinator, c, x + " " + z);
            player.sendMessage(Text.literal((view.index() + 1) + ". " + plan.message()), false);
        }
    }

    static MapData build(ServerPlayerEntity player, Coordinator coordinator) {
        MinecraftServer server = player.getServer();
        ServerWorld world = player.getServerWorld();
        String dimension = CannonIdentityService.dimensionOf(world);

        List<MapData.Cannon> cannons = new ArrayList<>();
        for (CoordinatorService.View view : CoordinatorService.views(server, coordinator)) {
            CannonIdentity c = view.registration().cannon();
            if (!c.dimension().equals(dimension)) continue;
            float bearing = Float.NaN;
            float reach = -1F;
            // stale means the chunk is not loaded: do not touch the block entity (that would load the chunk).
            if (!view.stale() && view.state() != CannonState.INVALID
                && world.getBlockEntity(new BlockPos(c.x(), c.y(), c.z())) instanceof CannonMountBlockEntity mount) {
                Vec3d bore = CbcBridge.bore(mount);
                if (bore != null) bearing = (float) SliceGeometry.bearingOf(bore.x(), bore.z());
                reach = reachOf(world, mount);
            }
            cannons.add(new MapData.Cannon(c.x(), c.y(), c.z(), c.generation(), view.state().ordinal(), view.stale(), bearing, reach));
        }

        List<MapData.Cell> cells = new ArrayList<>();
        IntelligenceHistory history = HistoryStore.get(server).existing(HistoryStore.key(coordinator.id(), dimension));
        if (history != null) {
            List<HistoryCell> sorted = history.cells();
            sorted.sort(Comparator.comparingLong(HistoryCell::lastTouchedTick).reversed());
            int total = 0;
            for (HistoryCell cell : sorted) {
                HistoryCell.Version latest = cell.latestVersion();
                if (latest == null) continue;
                int[] pairs = new int[Math.min(cell.latest().size(), MapData.maxPairsPerCell()) * 2];
                int i = 0;
                for (Map.Entry<Integer, Integer> e : cell.latest().entrySet()) {
                    if (i >= pairs.length) break;
                    pairs[i++] = e.getKey();
                    pairs[i++] = e.getValue();
                }
                if (cells.size() >= MapData.maxCells() || total + pairs.length / 2 > MAX_TOTAL_PAIRS) break;
                total += pairs.length / 2;
                cells.add(new MapData.Cell(cell.cellX(), cell.cellZ(), latest.provenance().ordinal(), latest.lastConfirmedTick(),
                    latest.number(), latest.discrepancy(), pairs));
            }
        }
        List<MapData.Marker> markers = new ArrayList<>();
        SpotterLog spotterLog = SpotterStore.get(server).existing(coordinator.id());
        if (spotterLog != null) {
            long nowWall = System.currentTimeMillis();
            for (DeploymentMarker m : spotterLog.activeMarkers(nowWall)) {
                if (!m.dimension().equals(dimension)) continue;
                int left = (int) Math.max(0, (SpotterLog.MARKER_LIFETIME_MILLIS - (nowWall - m.wallMillis())) / 60_000L);
                markers.add(new MapData.Marker(m.x(), m.y(), m.z(), left));
            }
        }
        return new MapData(coordinator.id(), dimension, server.getOverworld().getTime(), cannons, cells, markers);
    }

    /** The greatest range the band planner covers for this cannon now (the same envelope a salvo would use); negative when none. */
    private static float reachOf(ServerWorld world, CannonMountBlockEntity mount) {
        CbcBridge.Outcome outcome = CbcBridge.reference(world, mount);
        if (!outcome.isOk()) return -1F;
        CbcBridge.Snapshot s = outcome.snapshot();
        Vec3d muzzle = s.input().muzzlePosition();
        double ground = TerrainSampler.referenceGroundHeight(world, muzzle);
        double altitude = TerrainReference.altitudeRelativeToMuzzle(ground, muzzle.y());
        BandPlanner.Envelope envelope = BandPlanner.envelope(s.input().ballisticProfile(), s.input().chargePowerAsLaunchSpeed(),
            s.minElevationDegrees(), s.maxElevationDegrees(), altitude);
        return envelope.usable() ? (float) envelope.maxRange() : -1F;
    }
}
