package dev.CAOproject.artilleryoptics.sim;

/**
 * The ballistic values used by CBC's AbstractCannonProjectile.
 * Values are per Minecraft tick, not per second.
 */
public record BallisticProfile(
    double gravity,
    double drag,
    boolean quadraticDrag,
    double dimensionGravityMultiplier,
    double dimensionDragMultiplier
) {
    public BallisticProfile {
        if (!Double.isFinite(gravity) || !Double.isFinite(drag)
            || !Double.isFinite(dimensionGravityMultiplier)
            || !Double.isFinite(dimensionDragMultiplier)) {
            throw new IllegalArgumentException("Ballistic profile values must be finite");
        }
        if (drag < 0 || dimensionGravityMultiplier < 0 || dimensionDragMultiplier < 0) {
            throw new IllegalArgumentException("Drag and dimension multipliers cannot be negative");
        }
    }

    /** Example only; the live CBC projectile profile must replace this value. */
    public static BallisticProfile exampleDefault() {
        return new BallisticProfile(-0.05, 0.01, false, 1.0, 1.0);
    }
}
