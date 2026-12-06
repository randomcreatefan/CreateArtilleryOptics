package dev.CAOproject.artilleryoptics.recon;

import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * One completed landing observation. It keeps its originating cannon (mount key) and probe, and is independent of
 * the probe simulation that produced it.
 */
public record SphereObservation(
    String mountKey,
    int salvoId,
    int probeId,
    Vec3d center,
    double radius,
    long createdTick,
    SphereScan scan
) {
    /** The specified observation radius, in blocks. */
    public static final double RADIUS = 10.0;
}
