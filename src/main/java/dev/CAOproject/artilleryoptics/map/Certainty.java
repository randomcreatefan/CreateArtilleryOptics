// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import dev.CAOproject.artilleryoptics.history.Provenance;
import dev.CAOproject.artilleryoptics.recon.ReconStore;

/**
 * The map's certainty vocabulary. It is always written out, never conveyed by colour alone. A probe sphere is LIVE for 30 s after
 * it landed, then STALE; a Spotter scan or a site survey pass is CONFIRMED at the moment of the read (same 30 s window, and a survey keeps refreshing it), then STALE; a prediction is
 * ESTIMATED; anything never observed is UNKNOWN. Nothing is promoted by hand.
 */
public enum Certainty {
    UNKNOWN, ESTIMATED, STALE, CONFIRMED, LIVE;

    public static Certainty ofObservation(Provenance provenance, long ageTicks) {
        boolean fresh = ageTicks <= ReconStore.LIVE_TICKS;
        if (!fresh) return STALE;
        return provenance == Provenance.PROBE ? LIVE : CONFIRMED; // a Spotter scan and a site survey read the loaded world directly
    }
}
