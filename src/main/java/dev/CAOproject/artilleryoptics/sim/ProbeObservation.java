// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/** A block surface seen from a probe's temporary observation point. */
public record ProbeObservation(
    int probeId,
    long simulationTick,
    Vec3d observerPosition,
    Vec3d hitPosition,
    String blockId,
    double distance
) {}
