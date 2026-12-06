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
