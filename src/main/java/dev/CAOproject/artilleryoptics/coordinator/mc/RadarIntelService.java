// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.history.HistoryCell;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.mc.HistoryStore;
import dev.CAOproject.artilleryoptics.recon.IntelSelection;
import dev.CAOproject.artilleryoptics.recon.RadarProjection;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import dev.CAOproject.artilleryoptics.spotter.DeploymentMarker;
import dev.CAOproject.artilleryoptics.spotter.SpotterLog;
import dev.CAOproject.artilleryoptics.spotter.mc.SpotterStore;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Radar readback: a player holding a linked Designator gets, every second, whatever the Coordinators that cannon is registered on
 * know about the ground near it (history cells from probes and Spotter scans, plus live Spotter deployment markers), so the radar
 * is not limited to what that one cannon's own probes saw. Only Coordinators the player is authorized on count; a cannon registered
 * on several of them reads from all of them (the radar keeps the newer observation of each column). Only cells within the radar's
 * widest reach are sent, nearest first, within a column budget, and a packet goes out only when something changed. Reads only what
 * is already stored: it loads no chunks and scans nothing. NOT compiled or tested through Loom yet; the cell selection is
 * unit-tested (recon/IntelSelection).
 */
public final class RadarIntelService {
    private static final int INTERVAL_TICKS = 20;
    private static final int MAX_COLUMNS = 40_000;

    private static final Map<UUID, Long> LAST = new HashMap<>();

    private RadarIntelService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RadarIntelService::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LAST.clear());
    }

    private record Source(IntelligenceHistory history, HistoryCell cell) {}

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % INTERVAL_TICKS != 0) return;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ItemStack sight = SightLink.held(player);
            SightLink.Target target = sight == null ? null : SightLink.read(sight);
            if (target == null) {
                LAST.remove(player.getUuid()); // the client clears its copy when the Designator leaves the hand
                continue;
            }
            String dimension = target.dimension().toString();
            double cx = target.pos().getX() + 0.5;
            double cz = target.pos().getZ() + 0.5;
            long now = server.getOverworld().getTime();
            long wall = System.currentTimeMillis();

            List<Source> sources = new ArrayList<>();
            List<MapData.Marker> markers = new ArrayList<>();
            for (Coordinator coordinator : CoordinatorStore.get(server).registry().all()) {
                if (!registeredHere(coordinator, dimension, target)) continue;
                if (!CoordinatorStore.get(server).registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) continue;
                IntelligenceHistory history = HistoryStore.get(server).existing(HistoryStore.key(coordinator.id(), dimension));
                if (history != null) for (HistoryCell cell : history.cells()) if (cell.latestVersion() != null) sources.add(new Source(history, cell));
                SpotterLog log = SpotterStore.get(server).existing(coordinator.id());
                if (log == null) continue;
                for (DeploymentMarker m : log.activeMarkers(wall)) {
                    if (!m.dimension().equals(dimension)) continue;
                    if (Math.hypot(m.x() - cx, m.z() - cz) > RadarProjection.MAX_RADIUS) continue;
                    int left = (int) Math.max(0, (SpotterLog.MARKER_LIFETIME_MILLIS - (wall - m.wallMillis())) / 60_000L);
                    markers.add(new MapData.Marker(m.x(), m.y(), m.z(), left));
                }
            }

            List<IntelSelection.Candidate> candidates = new ArrayList<>();
            for (Source s : sources) candidates.add(new IntelSelection.Candidate(s.cell().cellX(), s.cell().cellZ(), s.cell().latest().size()));
            List<MapData.Cell> cells = new ArrayList<>();
            long signature = 17;
            for (int index : IntelSelection.select(candidates, cx, cz, RadarProjection.MAX_RADIUS, MAX_COLUMNS, RadarIntel.maxCells())) {
                HistoryCell cell = sources.get(index).cell();
                HistoryCell.Version latest = cell.latestVersion();
                int[] pairs = new int[cell.latest().size() * 2];
                int i = 0;
                for (Map.Entry<Integer, Integer> e : cell.latest().entrySet()) {
                    pairs[i++] = e.getKey();
                    pairs[i++] = e.getValue();
                }
                cells.add(new MapData.Cell(cell.cellX(), cell.cellZ(), latest.provenance().ordinal(), latest.lastConfirmedTick(), latest.number(),
                    latest.discrepancy(), pairs));
                signature = signature * 31 + cell.cellX() * 7919L + cell.cellZ() * 104729L + latest.number() * 31L + latest.lastConfirmedTick();
            }
            for (MapData.Marker m : markers) signature = signature * 31 + m.x() * 3L + m.z() * 5L + m.minutesLeft();
            Long last = LAST.get(player.getUuid());
            if (last != null && last == signature) continue;
            if (last == null && cells.isEmpty() && markers.isEmpty()) {
                LAST.put(player.getUuid(), signature); // nothing to say, and the client already has nothing
                continue;
            }
            LAST.put(player.getUuid(), signature);
            PacketByteBuf buf = PacketByteBufs.create();
            new RadarIntel(cells, markers).write(buf);
            ServerPlayNetworking.send(player, CoordinatorNetworking.RADAR_INTEL, buf);
        }
    }

    private static boolean registeredHere(Coordinator coordinator, String dimension, SightLink.Target target) {
        for (Registration r : coordinator.registrations()) {
            var c = r.cannon();
            if (c.dimension().equals(dimension) && c.x() == target.pos().getX() && c.y() == target.pos().getY() && c.z() == target.pos().getZ()) return true;
        }
        return false;
    }
}
