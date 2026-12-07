// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter.mc;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.CoordinatorRegistry;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorService;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorStore;
import dev.CAOproject.artilleryoptics.history.HistoryObservation;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.history.mc.HistoryStore;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService;
import dev.CAOproject.artilleryoptics.recon.ReconCollector;
import dev.CAOproject.artilleryoptics.recon.SphereScan;
import dev.CAOproject.artilleryoptics.recon.mc.McWorldView;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import dev.CAOproject.artilleryoptics.spotter.DeploymentMarker;
import dev.CAOproject.artilleryoptics.spotter.SpotterCooldown;
import dev.CAOproject.artilleryoptics.spotter.SpotterObservation;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * Server side of the Spotter (M8). Binding: a Spotter belongs to exactly one Coordinator (rebindable, by an authorized player). Scanning:
 * using a bound Spotter scans a 25 block sphere around the player, feeds the terrain into the bound Coordinator's intelligence history
 * with SPOTTER provenance, logs the observation (200 per Coordinator) and records a deployment marker (60 real minutes). Observations go
 * only to the bound Coordinator, in the player's dimension, with no distance limit. NOT compiled or tested through Loom yet; the rules
 * (SpotterLog, SpotterCooldown, registry binding) are unit-tested.
 */
public final class SpotterService {
    public static final double RADIUS = 25.0;
    private static final SpotterCooldown COOLDOWN = new SpotterCooldown();

    private SpotterService() {}

    /** Sneak + use with a Coordinator in the other hand. Returns the message for the player. */
    public static String bind(ServerPlayerEntity player, ItemStack spotter, ItemStack coordinatorStack) {
        Coordinator coordinator = CoordinatorService.resolve(player, coordinatorStack).coordinator();
        CoordinatorStore store = CoordinatorStore.get(player.getServer());
        if (!store.registry().canUse(coordinator.id(), player.getUuid(), CoordinatorService.operator(player))) {
            return "You are not authorized on " + coordinator.id() + ".";
        }
        String id = SpotterStack.idOrIssue(spotter);
        CoordinatorRegistry.BindResult result = store.registry().bindSpotter(coordinator.id(), id);
        store.markDirty();
        ArtilleryOptics.LOGGER.info("[spotter] {} bound to {} by {}: {}", id, coordinator.id(), player.getName().getString(), result);
        return switch (result) {
            case BOUND -> "Spotter " + id + " bound to " + coordinator.id() + ".";
            case REBOUND -> "Spotter " + id + " moved to " + coordinator.id() + ".";
            case ALREADY_BOUND -> "Spotter " + id + " is already bound to " + coordinator.id() + ".";
            default -> "Could not bind.";
        };
    }

    /** Plain use. Returns the message for the player and whether a scan was made. */
    public static String scan(ServerPlayerEntity player, ItemStack spotter) {
        MinecraftServer server = player.getServer();
        ServerWorld world = player.getServerWorld();
        String id = SpotterStack.idOrIssue(spotter);
        CoordinatorStore coordinators = CoordinatorStore.get(server);
        String coordinatorId = coordinators.registry().spotterBinding(id);
        if (coordinatorId == null) return "Spotter " + id + " is not bound. Sneak + use with a Coordinator in the other hand.";
        long tick = server.getOverworld().getTime();
        if (!COOLDOWN.tryUse(id, tick)) return "Spotter cooling down: " + (int) Math.ceil(COOLDOWN.remainingTicks(id, tick) / 20.0) + " s.";

        Vec3d center = new Vec3d(player.getX(), player.getY(), player.getZ());
        SphereScan scan = ReconCollector.collect(new McWorldView(world), center, RADIUS);
        String dimension = CannonIdentityService.dimensionOf(world);
        long wall = System.currentTimeMillis();

        HistoryStore histories = HistoryStore.get(server);
        var updates = histories.history(HistoryStore.key(coordinatorId, dimension)).record(
            new HistoryObservation(scan.columns(), tick, Provenance.SPOTTER, "spotter " + id + " by " + player.getName().getString()));
        histories.markDirty();
        int versioned = 0;
        boolean discrepancy = false;
        for (IntelligenceHistory.Update u : updates) {
            if (u.kind() == IntelligenceHistory.Kind.NEW_CELL || u.kind() == IntelligenceHistory.Kind.NEW_VERSION) versioned++;
            discrepancy |= u.discrepancy();
        }

        SpotterObservation observation = new SpotterObservation(id, player.getUuid(), dimension, center.x(), center.y(), center.z(), tick, wall,
            scan.surfaceBlocks(), scan.unknownBlocks(), scan.totalBlocks());
        DeploymentMarker marker = new DeploymentMarker(player.getUuid(), dimension, (int) Math.floor(center.x()), (int) Math.floor(center.y()),
            (int) Math.floor(center.z()), wall, id, tick);
        SpotterStore spotters = SpotterStore.get(server);
        spotters.log(coordinatorId).record(observation, marker);
        spotters.markDirty();
        ArtilleryOptics.LOGGER.info("[spotter] {} scan by {} for {}: {} surface, {} unknown of {} blocks, {} cell(s) updated{}", id,
            player.getName().getString(), coordinatorId, scan.surfaceBlocks(), scan.unknownBlocks(), scan.totalBlocks(), versioned,
            discrepancy ? ", DISCREPANCY" : "");
        return String.format("Scan sent to %s: %d surface blocks, %.0f%% of the sphere read, %d map cell(s) updated%s.", coordinatorId,
            scan.surfaceBlocks(), observation.confidence() * 100.0, versioned, discrepancy ? ", discrepancy flagged" : "");
    }
}
