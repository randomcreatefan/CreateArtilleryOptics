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
