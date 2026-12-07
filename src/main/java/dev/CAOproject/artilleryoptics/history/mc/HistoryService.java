// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history.mc;

import java.util.List;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorStore;
import dev.CAOproject.artilleryoptics.history.HistoryObservation;
import dev.CAOproject.artilleryoptics.history.IntelligenceHistory;
import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityStore;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import net.minecraft.server.world.ServerWorld;

/**
 * Feeds finished probe observations into the intelligence history of every Coordinator that has the observing cannon registered
 * (and its identity still valid). Called once per completed sphere scan from the recon service, so it only runs while
 * reconnaissance is enabled. Spotter observations will use the same entry with {@link Provenance#SPOTTER} (M8). NOT compiled or tested
 * through Loom yet; the history rules are unit-tested.
 */
public final class HistoryService {
    private HistoryService() {}

    public static void onProbeObservation(ServerWorld world, SphereObservation observation) {
        CoordinatorStore coordinators = CoordinatorStore.get(world.getServer());
        CannonIdentityStore identities = CannonIdentityStore.get(world.getServer());
        HistoryStore histories = null;
        for (Coordinator coordinator : coordinators.registry().all()) {
            for (Registration registration : coordinator.registrations()) {
                var cannon = registration.cannon();
                String mountKey = cannon.dimension() + ":" + cannon.x() + "," + cannon.y() + "," + cannon.z();
                if (!mountKey.equals(observation.mountKey()) || !identities.registry().isValid(cannon)) continue;
                if (histories == null) histories = HistoryStore.get(world.getServer());
                String source = "probe " + observation.probeId() + " salvo " + observation.salvoId() + " from " + cannon.format();
                List<IntelligenceHistory.Update> updates = histories.history(HistoryStore.key(coordinator.id(), cannon.dimension()))
                    .record(new HistoryObservation(observation.scan().columns(), observation.createdTick(), Provenance.PROBE, source));
                histories.markDirty();
                for (IntelligenceHistory.Update u : updates) {
                    if (u.kind() == IntelligenceHistory.Kind.NOTHING) continue;
                    ArtilleryOptics.LOGGER.info("[history] {} {} cell ({}, {}): {} v{} changed {} refined {}{}", coordinator.id(), cannon.dimension(), u.cellX(),
                        u.cellZ(), u.kind(), u.version(), u.changed(), u.refined(), u.discrepancy() ? " DISCREPANCY" : "");
                }
            }
        }
    }
}
