// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity;

/**
 * How a Designator's link relates to the cannon that is assembled at its mount now. A link records the cannon's
 * generation when it is made; a cannon that is disassembled and assembled again gets the next generation, so the old link
 * is STALE (it still points at the right mount position but at a cannon that no longer exists). Links made before identities
 * existed carry no generation and are UNKNOWN. This is bookkeeping for display and for the Coordinator's registration
 * checks; the Designator itself keeps working with a stale link.
 */
public enum LinkState {
    NO_CANNON, UNKNOWN_LINK, CURRENT, STALE;

    /** {@code linkedGeneration} 0 = none recorded; {@code currentGeneration} 0 = no cannon assembled at the mount. */
    public static LinkState of(int linkedGeneration, int currentGeneration) {
        if (currentGeneration <= 0) return NO_CANNON;
        if (linkedGeneration <= 0) return UNKNOWN_LINK;
        return linkedGeneration == currentGeneration ? CURRENT : STALE;
    }
}
