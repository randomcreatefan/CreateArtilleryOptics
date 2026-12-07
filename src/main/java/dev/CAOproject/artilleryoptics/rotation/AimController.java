// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.rotation;

/**
 * One tick of rate-limited aiming, in the measured frame (compass bearing and elevation of the bore). The caller turns the result
 * into mount angle changes. Elevation is clamped to the cannon's own limits; bearing takes the short way round. Pure.
 */
public final class AimController {
    public static final double TOLERANCE_DEGREES = 0.05;
    /** Largest change commanded per tick while the direction of the mount's angles is still unknown. */
    public static final double CALIBRATION_STEP_DEGREES = 1.0;

    public record Pose(double bearing, double elevation) {}

    public record Step(double dBearing, double dElevation, boolean arrived, double targetElevation) {}

    private AimController() {}

    /** Signed shortest turn from {@code current} to {@code target}, in (-180, 180]. */
    public static double angleDiff(double target, double current) {
        double d = (target - current) % 360.0;
        if (d > 180.0) d -= 360.0;
        else if (d <= -180.0) d += 360.0;
        return d;
    }

    private static double clamp(double v, double limit) { return Math.max(-limit, Math.min(limit, v)); }

    public static Step step(Pose current, Pose target, double maxBearingStep, double maxElevationStep, double minElevation, double maxElevation) {
        double elevation = Math.max(minElevation, Math.min(maxElevation, target.elevation()));
        double db = angleDiff(target.bearing(), current.bearing());
        double de = elevation - current.elevation();
        boolean arrived = Math.abs(db) <= TOLERANCE_DEGREES && Math.abs(de) <= TOLERANCE_DEGREES;
        return new Step(clamp(db, maxBearingStep), clamp(de, maxElevationStep), arrived, elevation);
    }
}
