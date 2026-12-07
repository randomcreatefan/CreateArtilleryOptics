// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter;

import java.util.UUID;

/**
 * Where a player stood when they activated a Spotter, kept apart from the observation it produced. It expires on its own (real elapsed
 * time) and can be cleared by hand; neither ever deletes the observation or the intelligence. {@code spotterId} and {@code observationTick}
 * link it to its observation.
 */
public record DeploymentMarker(UUID player, String dimension, int x, int y, int z, long wallMillis, String spotterId, long observationTick) {}
