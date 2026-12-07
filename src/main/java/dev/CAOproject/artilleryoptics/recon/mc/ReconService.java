// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.history.mc.HistoryService; // M9-HOOK
import dev.CAOproject.artilleryoptics.integration.ProbeRuntime;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.recon.ReconCollector;
import dev.CAOproject.artilleryoptics.recon.ReconStore;
import dev.CAOproject.artilleryoptics.recon.ReconTracker;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import dev.CAOproject.artilleryoptics.recon.SphereScan;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

/**
 * Server side of M3. NOT compiled or tested through Loom yet. Everything here is inert unless
 * {@link ReconConfig#enabled()} is true.
 *
 * Each tick it (1) polls every world's probe manager for newly landed probes, (2) scans at most
 * {@value #MAX_SCANS_PER_TICK} landing spheres (a sphere is about 4,200 block reads, so a full salvo landing in one tick
 * is spread out instead of spiking the tick), (3) expires old observations, and (4) sends each Designator holder the
 * observations of the cannon they are linked to when they change, and once a second to refresh ages.
 */
public final class ReconService {
    private static final int MAX_SCANS_PER_TICK = 2;
    private static final int MAX_SENT = 150;
    private static final int SEND_INTERVAL_TICKS = 4;
    private static final String CHANNEL = "recon_results";
    public static final Identifier RESULTS = new Identifier(ArtilleryOptics.MOD_ID, CHANNEL);
    /** Column grids for the radar and slice, sent only when the cannon's observations change. */
    public static final Identifier GRIDS = new Identifier(ArtilleryOptics.MOD_ID, "recon_grids");

    private static final ReconStore STORE = new ReconStore();
    private static final Map<ServerWorld, ReconTracker> TRACKERS = new WeakHashMap<>();
    private static final ArrayDeque<Pending> PENDING = new ArrayDeque<>();
    private static final Map<UUID, Long> LAST_SENT_VERSION = new HashMap<>();
    private static final Map<UUID, Long> LAST_GRID_VERSION = new HashMap<>();

    private record Pending(ServerWorld world, ReconTracker.Landing landing) {}

    private ReconService() {}

    public static ReconStore store() { return STORE; }

    public static int pending() { return PENDING.size(); }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ReconService::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            ReconCommand.register(dispatcher));
    }

    /** Drops everything M3 holds; used when it is switched off. */
    public static void reset() {
        PENDING.clear();
        TRACKERS.clear();
        LAST_SENT_VERSION.clear();
        LAST_GRID_VERSION.clear();
        STORE.clearAll();
    }

    private static void tick(MinecraftServer server) {
        if (!ReconConfig.enabled()) return;
        long now = server.getOverworld().getTime();

        for (ServerWorld world : server.getWorlds()) {
            ReconTracker tracker = TRACKERS.computeIfAbsent(world, ignored -> new ReconTracker());
            for (ReconTracker.Landing landing : tracker.poll(ProbeRuntime.manager(world), STORE)) {
                PENDING.add(new Pending(world, landing));
            }
        }

        for (int i = 0; i < MAX_SCANS_PER_TICK && !PENDING.isEmpty(); i++) {
            Pending next = PENDING.poll();
            try {
                SphereScan scan = ReconCollector.collect(new McWorldView(next.world()), next.landing().position(),
                    SphereObservation.RADIUS);
                SphereObservation observation = new SphereObservation(next.landing().mountKey(), next.landing().salvoId(),
                    next.landing().probeId(), next.landing().position(), SphereObservation.RADIUS, now, scan);
                STORE.add(observation);
                HistoryService.onProbeObservation(next.world(), observation); // M9-HOOK
            } catch (RuntimeException e) {
                ArtilleryOptics.LOGGER.error("[recon] scan failed for probe {} on {}", next.landing().probeId(),
                    next.landing().mountKey(), e);
            }
        }

        if (server.getTicks() % 20 == 0) STORE.expire(now);
        if (server.getTicks() % SEND_INTERVAL_TICKS != 0) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ItemStack sight = SightLink.held(player);
            if (sight == null) {
                LAST_SENT_VERSION.remove(player.getUuid());
                LAST_GRID_VERSION.remove(player.getUuid());
                continue;
            }
            SightLink.Target target = SightLink.read(sight);
            if (target == null) continue;
            ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, target.dimension()));
            if (world == null) continue;
            String key = CbcBridge.mountKey(world, target.pos());
            long version = STORE.version(key);
            Long lastGrid = LAST_GRID_VERSION.get(player.getUuid());
            if (lastGrid == null || lastGrid != version) {
                LAST_GRID_VERSION.put(player.getUuid(), version);
                PacketByteBuf grids = PacketByteBufs.create();
                ReconGrids.write(grids, recent(key));
                ServerPlayNetworking.send(player, GRIDS, grids);
            }
            Long last = LAST_SENT_VERSION.get(player.getUuid());
            boolean refreshAges = !STORE.observations(key).isEmpty() && server.getTicks() % 20 == 0;
            if (last != null && last == version && !refreshAges) continue;
            LAST_SENT_VERSION.put(player.getUuid(), version);
            PacketByteBuf buf = PacketByteBufs.create();
            view(key, now).write(buf);
            ServerPlayNetworking.send(player, RESULTS, buf);
        }
    }

    /** Newest observations of a cannon, at most {@link #MAX_SENT}: earlier salvos are kept, so there can be many. */
    private static List<SphereObservation> recent(String mountKey) {
        List<SphereObservation> all = STORE.observations(mountKey);
        return all.size() <= MAX_SENT ? all : all.subList(all.size() - MAX_SENT, all.size());
    }

    private static ReconView view(String mountKey, long now) {
        List<ReconView.Sphere> spheres = new java.util.ArrayList<>();
        for (SphereObservation o : recent(mountKey)) {
            SphereScan s = o.scan();
            spheres.add(new ReconView.Sphere(o.probeId(), o.salvoId(),
                ReconStore.freshness(o, now) == ReconStore.Freshness.LIVE, (int) ((now - o.createdTick()) / 20L),
                (float) o.center().x(), (float) o.center().y(), (float) o.center().z(),
                s.surfaceBlocks(), s.unbreakableBlocks(), s.unknownBlocks(), s.totalBlocks(), s.blockTypes(),
                (float) s.medianHardness(), (float) s.medianBlastResistance(),
                (float) s.medianCbcToughness(), (float) s.medianCbcHardness()));
        }
        return new ReconView(spheres);
    }
}
