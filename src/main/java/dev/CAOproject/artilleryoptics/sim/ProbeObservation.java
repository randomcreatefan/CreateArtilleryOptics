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
