// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

public record ProbeSettings(
    int maximumFlightTicks,
    double maximumFlightDistance,
    int observationIntervalTicks,
    double observationRange,
    int maximumObservationsPerProbe,
    int cooldownTicks,
    int resultRetentionTicks
) {
    public ProbeSettings {
        if (maximumFlightTicks < 1 || maximumFlightDistance <= 0
            || observationIntervalTicks < 1 || observationRange <= 0
            || maximumObservationsPerProbe < 1 || cooldownTicks < 0
            || resultRetentionTicks < 0) {
            throw new IllegalArgumentException("Invalid probe settings");
        }
    }

    /**
     * No per-mount cooldown (the player's probe magazine limits launches) and results that stay until that mount's next salvo (retention is effectively unlimited) at 20 ticks per second. Results also disappear
     * as soon as the next salvo launches from the same mount.
     */
    public static ProbeSettings defaults() {
        return new ProbeSettings(400, 1200.0, 4, 128.0, 256, 0, Integer.MAX_VALUE);
    }
}
