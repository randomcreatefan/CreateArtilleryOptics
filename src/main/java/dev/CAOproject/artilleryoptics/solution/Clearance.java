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
 * and the slope the shell is meant to land on). Light cover in the terminal zone (a surface only a few blocks above its
 * neighbours, such as foliage or a fence) does not block: the shell detonates on it at the target. Pure; no Minecraft classes.
 */
public final class Clearance {
    public static final double START_MARGIN = 4.0;
    public static final double END_MARGIN = 3.0;
    /**
     * A surface at most this many blocks above the median of its known neighbours reads as light cover (foliage, a fence, a
     * small shed): an HE shell detonates on it at the target instead of stopping short, so it does not block an arc there.
     */
    public static final double MINOR_OBSTACLE_BLOCKS = 8.0;
    /** Light cover only excuses an arc this many blocks before the target: further out the shell really would land short. */
    public static final double MINOR_ZONE_BLOCKS = 15.0;
    /** Known neighbours (of the 24 sampled) needed before light cover is recognised; sparse data stays conservative. */
    private static final int MINOR_NEIGHBOURS = 9;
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

    public record Result(Status status, double blockedAtDistance, double terrainTop, double shellY, int knownColumns, int minorObstructions) {}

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
        java.util.Set<Long> excused = new java.util.HashSet<>();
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
                if (d >= endAt) return finish(seen, null, excused.size());
                if (d < START_MARGIN) continue;
                int wx = (int) Math.floor(muzzle.x() + dirX * d);
                int wz = (int) Math.floor(muzzle.z() + dirZ * d);
                double top = terrain.topFace(wx, wz);
                if (Double.isNaN(top)) continue;
                long columnKey = ((long) wx << 32) ^ (wz & 0xFFFFFFFFL);
                seen.add(columnKey);
                if (muzzle.y() + y < top) {
                    if (!isMinorCover(top, wx, wz, d, targetDistance, terrain)) {
                        return finish(seen, new double[] {d, top, muzzle.y() + y}, excused.size());
                    }
                    excused.add(columnKey);
                }
            }
            if (next.y() <= targetAltitude && velocity.y() < 0.0) return finish(seen, null, excused.size());
            position = next;
        }
        return finish(seen, null, excused.size());
    }

    /** True when a surface is light cover in the terminal zone: at most {@link #MINOR_OBSTACLE_BLOCKS} above the median of its
     * known neighbours, within {@link #MINOR_ZONE_BLOCKS} of the end margin. Sparse surroundings keep it blocking. */
    private static boolean isMinorCover(double top, int wx, int wz, double distance, double targetDistance, TerrainHeights terrain) {
        if (distance < targetDistance - END_MARGIN - MINOR_ZONE_BLOCKS) return false;
        double[] known = new double[24];
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                double t = terrain.topFace(wx + dx, wz + dz);
                if (!Double.isNaN(t)) known[n++] = t;
            }
        }
        if (n < MINOR_NEIGHBOURS) return false;
        java.util.Arrays.sort(known, 0, n);
        double median = n % 2 == 1 ? known[n / 2] : (known[n / 2 - 1] + known[n / 2]) / 2.0;
        double rise = top - median;
        return rise > 0.0 && rise <= MINOR_OBSTACLE_BLOCKS; // a column at the median is ground, not cover
    }

    private static Result finish(java.util.Set<Long> seen, double[] blocked, int minor) {
        if (blocked != null) return new Result(Status.BLOCKED, blocked[0], blocked[1], blocked[2], seen.size(), minor);
        return new Result(seen.isEmpty() ? Status.NO_DATA : Status.CLEAR, Double.NaN, Double.NaN, Double.NaN, seen.size(), minor);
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

    /**
     * One compact verdict line for the sight's target panel: each arc's standing against probed ground, in the solver's order, for
     * example {@code PROBED: LOW BLOCKED@87  HIGH CLEAR} (the flat arc meets known ground 87 blocks out). BLOCKED@ is the distance
     * along the firing line where the trajectory dips below known terrain. Null when there is nothing to say: no solutions, or every
     * arc is NO_DATA because no probed column lies on the path, so the reply is left exactly as it would be without the check.
     * Pure text; the caller places it in the panel.
     */
    public static String summary(List<Checked> checked) {
        if (checked.isEmpty()) return null;
        StringBuilder line = new StringBuilder("PROBED:");
        boolean anyData = false;
        for (Checked c : checked) {
            Status status = c.clearance().status();
            anyData |= status != Status.NO_DATA;
            line.append(' ').append(c.solution().branch() == FiringSolution.Branch.HIGH ? "HIGH" : "LOW");
            switch (status) {
                case CLEAR -> line.append(" CLEAR");
                case BLOCKED -> line.append(String.format(java.util.Locale.ROOT, " BLOCKED@%.0f", c.clearance().blockedAtDistance()));
                case NO_DATA -> line.append(" NO DATA");
            }
        }
        return anyData ? line.toString() : null;
    }
}
