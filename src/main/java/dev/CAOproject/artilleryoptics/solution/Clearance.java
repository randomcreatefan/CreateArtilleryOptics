// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.CbcPhysics;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

/**
 * Checks a firing solution's mean trajectory against PROBED terrain only (the same integrator as Ballistics, sampled at most every
 * half block). Unobserved columns are skipped, never assumed empty or solid, so the result is "clear of what is known", not a
 * guarantee. The first few blocks after the muzzle and the last few before the target are not checked (the cannon's own surroundings,
 * and the slope the shell is meant to land on). Pure; no Minecraft classes.
 */
public final class Clearance {
    public static final double START_MARGIN = 4.0;
    public static final double END_MARGIN = 3.0;
    private static final double MAX_STEP = 0.5;
    private static final int MAX_TICKS = 4000;

    public enum Status {
        /** Every sampled column with known terrain lies below the trajectory. */
        CLEAR,
        /** The trajectory dips below known terrain before the target. */
        BLOCKED,
        /** No column along the path is known, so nothing can be said. */
        NO_DATA
    }

    public record Result(Status status, double blockedAtDistance, double terrainTop, double shellY, int knownColumns) {}

    private Clearance() {}

    public static Result check(BallisticProfile profile, double launchSpeed, double elevationDegrees, Vec3d muzzle,
                               double bearingDegrees, double targetDistance, double targetAltitude, TerrainHeights terrain) {
        double e = Math.toRadians(elevationDegrees);
        double b = Math.toRadians(bearingDegrees);
        double dirX = Math.sin(b);
        double dirZ = -Math.cos(b);
        double endAt = targetDistance - END_MARGIN;
        Vec3d position = Vec3d.ZERO;
        Vec3d velocity = new Vec3d(launchSpeed * Math.cos(e), launchSpeed * Math.sin(e), 0.0);
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int tick = 0; tick < MAX_TICKS; tick++) {
            Vec3d acceleration = CbcPhysics.forces(profile, velocity, 0.0);
            Vec3d next = CbcPhysics.nextPosition(position, velocity, acceleration);
            velocity = CbcPhysics.nextVelocity(velocity, acceleration);
            double dx = next.x() - position.x();
            int steps = Math.max(1, (int) Math.ceil(Math.hypot(dx, next.y() - position.y()) / MAX_STEP));
            for (int i = 1; i <= steps; i++) {
                double f = (double) i / steps;
                double d = position.x() + dx * f;
                double y = position.y() + (next.y() - position.y()) * f;
                if (d >= endAt) return finish(seen, null);
                if (d < START_MARGIN) continue;
                int wx = (int) Math.floor(muzzle.x() + dirX * d);
                int wz = (int) Math.floor(muzzle.z() + dirZ * d);
                double top = terrain.topFace(wx, wz);
                if (Double.isNaN(top)) continue;
                seen.add(((long) wx << 32) ^ (wz & 0xFFFFFFFFL));
                if (muzzle.y() + y < top) return finish(seen, new double[] {d, top, muzzle.y() + y});
            }
            if (next.y() <= targetAltitude && velocity.y() < 0.0) return finish(seen, null);
            position = next;
        }
        return finish(seen, null);
    }

    private static Result finish(java.util.Set<Long> seen, double[] blocked) {
        if (blocked != null) return new Result(Status.BLOCKED, blocked[0], blocked[1], blocked[2], seen.size());
        return new Result(seen.isEmpty() ? Status.NO_DATA : Status.CLEAR, Double.NaN, Double.NaN, Double.NaN, seen.size());
    }

    /** One solution with its clearance. */
    public record Checked(FiringSolution solution, Result clearance) {}

    /** Every solution of a result with its clearance on the given terrain, in the solver's order (LOW then HIGH). */
    public static List<Checked> checkAll(BallisticProfile profile, double launchSpeed, Vec3d muzzle, SolveResult result,
                                         TerrainHeights terrain) {
        List<Checked> out = new ArrayList<>();
        for (FiringSolution s : result.solutions()) {
            out.add(new Checked(s, check(profile, launchSpeed, s.elevationDegrees(), muzzle, result.bearingDegrees(),
                result.horizontalDistance(), result.altitude(), terrain)));
        }
        return out;
    }

    /**
     * The solution to aim with: the first one not blocked by probed terrain, preferring CLEAR over NO_DATA and LOW over HIGH within the
     * same standing. Null when there is none or every solution is blocked. This is how aiming over a mountain happens: the LOW arc
     * is blocked by the probed ridge, so the HIGH arc is chosen.
     */
    public static Checked choose(List<Checked> checked) {
        Checked best = null;
        for (Checked c : checked) {
            if (c.clearance().status() == Status.BLOCKED) continue;
            if (best == null || (best.clearance().status() == Status.NO_DATA && c.clearance().status() == Status.CLEAR)) best = c;
        }
        return best;
    }
}
