// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.Ballistics;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * Firing solutions for one target, from the project's own validated ballistics (Ballistics over CbcPhysics): no new solver, nothing
 * from CBC. The target is a point; the landing plane is its height. Elevations are the cannon's own limits (depression included, at most
 * 60), the given load's launch speed is the only speed used. Both branches are offered when they exist: LOW (flat, below the
 * elevation of greatest range) and HIGH (lofted, above it). Pure; no Minecraft classes.
 */
public final class FiringSolver {
    public static final double MIN_DEGREES = -60.0;
    public static final double MAX_DEGREES = 60.0;
    private static final double SCAN_STEP = 0.25;

    private FiringSolver() {}

    /** Compass bearing (0 = north = -Z, 90 = east = +X, clockwise) from one point to another, in 0..360. */
    public static double bearing(Vec3d from, Vec3d to) {
        double degrees = Math.toDegrees(Math.atan2(to.x() - from.x(), -(to.z() - from.z())));
        return degrees < 0.0 ? degrees + 360.0 : degrees;
    }

    public static SolveResult solve(BallisticProfile profile, double launchSpeed, double cannonMinDegrees, double cannonMaxDegrees,
                                    double maxScatterDegrees, Vec3d muzzle, Vec3d target) {
        double dx = target.x() - muzzle.x();
        double dz = target.z() - muzzle.z();
        double distance = Math.hypot(dx, dz);
        double altitude = target.y() - muzzle.y();
        double bearing = bearing(muzzle, target);
        if (!(launchSpeed > 0.0) || !Double.isFinite(distance) || !Double.isFinite(altitude) || distance < 1.0e-6) {
            return new SolveResult(SolveResult.Status.INVALID_INPUT, distance, bearing, altitude, Double.NaN, Double.NaN, List.of());
        }

        double lo = Math.max(cannonMinDegrees, MIN_DEGREES); // the mount's own depression limit
        double hi = Math.min(cannonMaxDegrees, MAX_DEGREES);
        double start = lo;
        while (start <= hi && Ballistics.rangeToAltitude(profile, launchSpeed, start, altitude) < 0.0) start += SCAN_STEP;
        if (hi <= lo || start > hi) {
            return new SolveResult(SolveResult.Status.NO_USABLE_ELEVATION, distance, bearing, altitude, Double.NaN, Double.NaN, List.of());
        }
        double peak = Ballistics.peakRangeElevation(profile, launchSpeed, start, hi, SCAN_STEP, altitude);
        double peakRange = Ballistics.rangeToAltitude(profile, launchSpeed, peak, altitude);
        double startRange = Ballistics.rangeToAltitude(profile, launchSpeed, start, altitude);
        double hiRange = Ballistics.rangeToAltitude(profile, launchSpeed, hi, altitude);
        boolean highExists = hi > peak + 1.0e-9 && hiRange >= 0.0;
        double minRange = highExists ? Math.min(startRange, hiRange) : startRange;

        if (distance > peakRange) {
            // Past the estimated reach: warn, do not refuse. The estimate is a mean trajectory, so give the best-reach elevation anyway.
            double scatterFar = distance * Math.tan(Math.toRadians(Math.max(0.0, maxScatterDegrees)));
            return new SolveResult(SolveResult.Status.MAY_BE_OOR, distance, bearing, altitude, minRange, peakRange,
                List.of(solution(FiringSolution.Branch.LOW, profile, launchSpeed, peak, altitude, scatterFar)));
        }
        // Nearer than any falling shot can land: a direct shot may still pass through the target on the way up.
        double scatterNear = distance * Math.tan(Math.toRadians(Math.max(0.0, maxScatterDegrees)));
        FiringSolution direct = distance < startRange ? direct(profile, launchSpeed, altitude, distance, lo, peak, scatterNear) : null;
        if (distance < minRange && direct == null) {
            return new SolveResult(SolveResult.Status.TOO_CLOSE, distance, bearing, altitude, minRange, peakRange, List.of());
        }

        double scatter = distance * Math.tan(Math.toRadians(Math.max(0.0, maxScatterDegrees)));
        List<FiringSolution> solutions = new ArrayList<>();
        if (direct != null) {
            solutions.add(direct);
        } else if (distance >= startRange) {
            double e = bisect(profile, launchSpeed, altitude, distance, start, peak, true);
            solutions.add(solution(FiringSolution.Branch.LOW, profile, launchSpeed, e, altitude, scatter));
        }
        if (highExists && distance >= hiRange) {
            double e = bisect(profile, launchSpeed, altitude, distance, peak, hi, false);
            solutions.add(solution(FiringSolution.Branch.HIGH, profile, launchSpeed, e, altitude, scatter));
        }
        return new SolveResult(SolveResult.Status.SOLVED, distance, bearing, altitude, minRange, peakRange, solutions);
    }

    /** The flat elevation whose trajectory is at the target's height when it is at the target's distance, or null. */
    private static FiringSolution direct(BallisticProfile profile, double speed, double altitude, double distance, double a, double b,
                                         double scatter) {
        double[] low = Ballistics.atDistance(profile, speed, a, distance);
        double[] top = Ballistics.atDistance(profile, speed, b, distance);
        if (top == null || top[0] < altitude || (low != null && low[0] > altitude)) return null;
        double lo = a;
        double hi = b;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2.0;
            double[] p = Ballistics.atDistance(profile, speed, mid, distance);
            if (p == null || p[0] < altitude) lo = mid; else hi = mid;
        }
        double e = (lo + hi) / 2.0;
        double[] p = Ballistics.atDistance(profile, speed, e, distance);
        return p == null ? null : new FiringSolution(FiringSolution.Branch.LOW, e, p[1], scatter);
    }

    private static FiringSolution solution(FiringSolution.Branch branch, BallisticProfile profile, double speed, double elevation,
                                           double altitude, double scatter) {
        return new FiringSolution(branch, elevation, Ballistics.timeToAltitude(profile, speed, elevation, altitude), scatter);
    }

    /** Bisection on a monotonic branch of the range curve: rising between the lowest elevation and the peak, falling above it. */
    private static double bisect(BallisticProfile profile, double speed, double altitude, double target, double a, double b, boolean rising) {
        double lo = a;
        double hi = b;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2.0;
            double range = Ballistics.rangeToAltitude(profile, speed, mid, altitude);
            boolean below = range < target;
            if (rising == below) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2.0;
    }
}
