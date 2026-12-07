// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

/**
 * State of a registered cannon as the Coordinator shows it. INVALID is sticky: it comes from the identity (a cannon that was
 * disassembled never becomes valid again), and a registration only leaves it by being re-added. An unloaded cannon is
 * UNAVAILABLE and the registration keeps its last known state, to be shown as stale, never as current.
 */
public enum CannonState {
    REGISTERED, OPERATIONAL, UNAVAILABLE, INVALID;

    /**
     * @param identityValid the registered generation is still the assembled one at that mount
     * @param loaded        the mount's chunk is loaded, so the state can be verified now
     * @param ready         a snapshot of the loaded cannon succeeds (breech, projectile and charge in order)
     */
    public static CannonState of(boolean identityValid, boolean loaded, boolean ready) {
        if (!identityValid) return INVALID;
        if (!loaded) return UNAVAILABLE;
        return ready ? OPERATIONAL : REGISTERED;
    }
}
