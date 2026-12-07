// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/** Snapshot captured from a mounted CBC cannon without consuming its loaded contents. */
public record ProbeInput(
    String mountKey,
    Vec3d muzzlePosition,
    Vec3d boreDirection,
    double chargePowerAsLaunchSpeed,
    BallisticProfile ballisticProfile
) {
    public ProbeInput {
        if (mountKey == null || mountKey.isBlank()) throw new IllegalArgumentException("mountKey is required");
        if (muzzlePosition == null || boreDirection == null || ballisticProfile == null) {
            throw new IllegalArgumentException("Probe input is incomplete");
        }
        if (!Double.isFinite(chargePowerAsLaunchSpeed) || chargePowerAsLaunchSpeed <= 0) {
            throw new IllegalArgumentException("CBC launch speed must be positive");
        }
    }
}
