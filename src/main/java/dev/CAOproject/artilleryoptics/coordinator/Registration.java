// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import dev.CAOproject.artilleryoptics.identity.CannonIdentity;

/** One cannon registered with a Coordinator. {@code lastKnown} is what was last verified, at {@code lastKnownTick} (world ticks). */
public record Registration(CannonIdentity cannon, long addedTick, CannonState lastKnown, long lastKnownTick) {
    public Registration withState(CannonState state, long tick) {
        return new Registration(cannon, addedTick, state, tick);
    }
}
