// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/** Pure-Java ballistic helpers built on {@link CbcPhysics}. */
public final class Ballistics {
    private static final int MAX_TICKS = 4000;

    private Ballistics() {}

    /**
     * Horizontal distance a projectile travels before it falls back to its launch altitude, in air (no fluid),
     * ignoring terrain. This is a property of one projectile, one charge and one dimension, never a universal
     * angle-to-range table. Returns -1 when there is no meaningful answer (non-positive speed, no upward
     * launch, or the projectile never comes back down within {@value #MAX_TICKS} ticks).
     */
    public static double levelRange(BallisticProfile profile, double launchSpeed, double elevationDegrees) {
        return rangeToAltitude(profile, launchSpeed, elevationDegrees, 0.0);
    }

    /**
     * Horizontal distance at which a projectile launched at {@code elevationDegrees} reaches the horizontal plane
     * {@code altitude} blocks above (positive) or below (negative) the muzzle, on its way down; the level range is the
     * case {@code altitude == 0}. Use a negative altitude when the ground lies below the muzzle: the projectile keeps falling
     * past the muzzle's own height, so it lands farther than the level range. Same air-only, terrain-free model as
     * {@link #levelRange}. Returns -1 when there is no answer (no speed, no upward launch, the plane is never reached from
     * above, or the projectile does not come down to it within {@value #MAX_TICKS} ticks).
     */
    public static double rangeToAltitude(BallisticProfile profile, double launchSpeed, double elevationDegrees, double altitude) {
        if (launchSpeed <= 0.0 || elevationDegrees <= -90.0 || elevationDegrees >= 90.0) return -1.0;
        double e = Math.toRadians(elevationDegrees);
        Vec3d position = Vec3d.ZERO;
        Vec3d velocity = new Vec3d(launchSpeed * Math.cos(e), launchSpeed * Math.sin(e), 0.0);
        for (int tick = 0; tick < MAX_TICKS; tick++) {
            Vec3d acceleration = CbcPhysics.forces(profile, velocity, 0.0);
            Vec3d next = CbcPhysics.nextPosition(position, velocity, acceleration);
            velocity = CbcPhysics.nextVelocity(velocity, acceleration);
            if (position.y() > altitude && next.y() <= altitude) {
                double t = (position.y() - altitude) / (position.y() - next.y());
                return position.x() + t * (next.x() - position.x());
            }
            if (velocity.y() < 0.0 && next.y() <= altitude) return -1.0; // already below the plane and still falling: it never reaches it
            position = next;
        }
        return -1.0;
    }

    /**
     * Flight time in ticks (fractional) until the projectile reaches the horizontal plane {@code altitude} blocks above or below the
     * muzzle on its way down, with the same integrator as {@link #rangeToAltitude}. Returns -1 when there is no answer.
     */
    public static double timeToAltitude(BallisticProfile profile, double launchSpeed, double elevationDegrees, double altitude) {
        if (launchSpeed <= 0.0 || elevationDegrees <= -90.0 || elevationDegrees >= 90.0) return -1.0;
        double e = Math.toRadians(elevationDegrees);
        Vec3d position = Vec3d.ZERO;
        Vec3d velocity = new Vec3d(launchSpeed * Math.cos(e), launchSpeed * Math.sin(e), 0.0);
        for (int tick = 0; tick < MAX_TICKS; tick++) {
            Vec3d acceleration = CbcPhysics.forces(profile, velocity, 0.0);
            Vec3d next = CbcPhysics.nextPosition(position, velocity, acceleration);
            velocity = CbcPhysics.nextVelocity(velocity, acceleration);
            if (position.y() > altitude && next.y() <= altitude) {
                double t = (position.y() - altitude) / (position.y() - next.y());
                return tick + t;
            }
            if (velocity.y() < 0.0 && next.y() <= altitude) return -1.0;
            position = next;
        }
        return -1.0;
    }

    /** {height relative to the muzzle, ticks} where the projectile is {@code distance} out, rising or falling; null if it never gets there. */
    public static double[] atDistance(BallisticProfile profile, double launchSpeed, double elevationDegrees, double distance) {
        double e = Math.toRadians(elevationDegrees);
        Vec3d position = Vec3d.ZERO;
        Vec3d velocity = new Vec3d(launchSpeed * Math.cos(e), launchSpeed * Math.sin(e), 0.0);
        for (int tick = 0; tick < MAX_TICKS; tick++) {
            Vec3d acceleration = CbcPhysics.forces(profile, velocity, 0.0);
            Vec3d next = CbcPhysics.nextPosition(position, velocity, acceleration);
            velocity = CbcPhysics.nextVelocity(velocity, acceleration);
            if (next.x() >= distance && next.x() > position.x()) {
                double t = (distance - position.x()) / (next.x() - position.x());
                return new double[] {position.y() + t * (next.y() - position.y()), tick + t};
            }
            position = next;
        }
        return null;
    }

    /**
     * The elevation, searched in {@code step}-degree increments between {@code minDegrees} and {@code maxDegrees}, at which
     * the level-ground range is greatest. Below it a range can be reached with a low (flat) angle; above it the same
     * ranges are reached again by a high angle. Returns -1 when no elevation in the interval has a range.
     */
    public static double peakRangeElevation(BallisticProfile profile, double launchSpeed, double minDegrees,
                                            double maxDegrees, double step) {
        return peakRangeElevation(profile, launchSpeed, minDegrees, maxDegrees, step, 0.0);
    }

    /** As above, for the range to the plane {@code altitude} blocks above (positive) or below (negative) the muzzle. */
    public static double peakRangeElevation(BallisticProfile profile, double launchSpeed, double minDegrees,
                                            double maxDegrees, double step, double altitude) {
        double bestElevation = -1.0;
        double bestRange = -1.0;
        for (double e = minDegrees; e <= maxDegrees + 1.0e-9; e += step) {
            double range = rangeToAltitude(profile, launchSpeed, e, altitude);
            if (range > bestRange) {
                bestRange = range;
                bestElevation = e;
            }
        }
        return bestElevation;
    }
}
