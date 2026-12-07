// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * Watches a probe manager from the outside and reports which probes have newly landed, and tells the store when a
 * cannon starts a new salvo. It only reads the manager's public accessors; the probe simulation is not modified.
 *
 * Each landing carries the salvo its probe was fired in (earlier salvos are kept, so a probe may belong to an older one).
 */
public final class ReconTracker {
    public record Landing(String mountKey, int salvoId, int probeId, Vec3d position) {}

    private final Set<String> reported = new HashSet<>();

    /** Polls once. New landings are returned exactly once each. */
    public List<Landing> poll(ProbeSalvoManager manager, ReconStore store) {
        List<Landing> landings = new ArrayList<>();
        Set<String> present = new HashSet<>();
        for (String mountKey : manager.mountKeys()) {
            ProbeSalvoManager.SalvoInfo salvo = manager.salvo(mountKey);
            int salvoId = salvo == null ? -1 : salvo.salvoId();
            if (salvo != null) store.onSalvo(mountKey, salvoId);
            for (ProbeFlight probe : manager.probes(mountKey)) {
                String id = mountKey + "#" + probe.id();
                present.add(id);
                if (probe.status() == ProbeFlight.Status.IMPACTED && reported.add(id)) {
                    int own = probe.salvoId() >= 0 ? probe.salvoId() : salvoId;
                    landings.add(new Landing(mountKey, own, probe.id(), probe.position()));
                }
            }
        }
        reported.retainAll(present); // forget probes the manager no longer holds
        return landings;
    }
}
