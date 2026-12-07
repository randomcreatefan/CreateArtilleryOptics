// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.bands;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.sim.Ballistics;

/**
 * Turns range bands into launch elevations using the real force model: nothing is scaled, boosted or simplified, the
 * launch speed is the cannon's, gravity and drag are CBC's.
 *
 * Bands are redesigned around what the cannon can actually do. The usable elevations are the cannon's own limits
 * (maximum depression is not used: only elevations of at least {@link #MIN_USABLE_DEGREES} count) capped at 60 degrees.
 * The envelope runs from the level range at the lowest usable elevation to the smaller of the greatest range the cannon
 * can reach and {@link #ENVELOPE_CAP}. The five bands split that envelope into equal widths, so every band corresponds to
 * elevations the cannon can really use and none is unreachable. Probes use the low (flat) branch below the peak elevation.
 *
 * Ranges are level-ground ranges (back to launch altitude); real terrain shifts where a probe lands, which is what the
 * probes are there to find out.
 */
public final class BandPlanner {
    public static final double MIN_USABLE_DEGREES = 1.0;
    public static final double HARD_MAX_DEGREES = 60.0;
    public static final double ENVELOPE_CAP = 600.0;
    /** Nothing closer than this is planned: targets nearer than 100 blocks are aimed by eye; this addon is about long range cannon play in the game. */
    public static final double MIN_RANGE = 100.0;
    private static final double SCAN_STEP = 0.25;

    private BandPlanner() {}

    public record Envelope(boolean usable, double minRange, double maxRange, double minElevation, double peakElevation,
                           double maxElevationForEnvelope, double altitude) {
        public double bandWidth() { return usable ? (maxRange - minRange) / RangeBand.values().length : 0.0; }
        public double bandStart(RangeBand band) { return minRange + band.ordinal() * bandWidth(); }
        public double bandEnd(RangeBand band) { return minRange + (band.ordinal() + 1) * bandWidth(); }
    }

    public record PlannedProbe(RangeBand band, int indexInBand, double targetRange, double elevationDegrees) {}

    /** Envelope for a landing plane at the muzzle's own height (the level range). */
    public static Envelope envelope(BallisticProfile profile, double launchSpeed, double cannonMinDegrees,
                                    double cannonMaxDegrees) {
        return envelope(profile, launchSpeed, cannonMinDegrees, cannonMaxDegrees, 0.0);
    }

    /**
     * Envelope for a landing plane {@code altitude} blocks above (positive) or below (negative) the muzzle, normally the
     * ground height around the cannon minus the muzzle height. Ranges are distances to that plane, so a cannon standing
     * above its ground no longer plans for landings at its own height. The lowest elevation used is the lowest one (at least
     * the cannon's minimum and {@link #MIN_USABLE_DEGREES}) that actually reaches the plane.
     */
    public static Envelope envelope(BallisticProfile profile, double launchSpeed, double cannonMinDegrees,
                                    double cannonMaxDegrees, double altitude) {
        double lo = Math.max(cannonMinDegrees, MIN_USABLE_DEGREES);
        double hi = Math.min(cannonMaxDegrees, HARD_MAX_DEGREES);
        if (launchSpeed <= 0.0 || hi <= lo) return new Envelope(false, 0, 0, lo, lo, lo, altitude);
        double start = lo;
        while (start <= hi && Ballistics.rangeToAltitude(profile, launchSpeed, start, altitude) < 0.0) start += SCAN_STEP;
        if (start > hi) return new Envelope(false, 0, 0, lo, lo, lo, altitude);
        double peak = Ballistics.peakRangeElevation(profile, launchSpeed, start, hi, SCAN_STEP, altitude);
        double peakRange = Ballistics.rangeToAltitude(profile, launchSpeed, peak, altitude);
        double minRange = Math.max(Ballistics.rangeToAltitude(profile, launchSpeed, start, altitude), MIN_RANGE);
        double maxRange = Math.min(peakRange, ENVELOPE_CAP);
        if (peak < 0 || minRange < 0 || maxRange <= minRange + 1.0) return new Envelope(false, 0, 0, lo, lo, lo, altitude);
        return new Envelope(true, minRange, maxRange, start, peak, peak, altitude);
    }

    /** One planned probe per allocated probe, ordered by band then by range. Empty if the envelope is not usable. */
    public static List<PlannedProbe> plan(BallisticProfile profile, double launchSpeed, Envelope envelope,
                                          BandAllocation allocation) {
        List<PlannedProbe> planned = new ArrayList<>();
        if (!envelope.usable()) return planned;
        for (RangeBand band : RangeBand.values()) {
            int count = allocation.count(band);
            double start = envelope.bandStart(band);
            double width = envelope.bandWidth();
            for (int i = 0; i < count; i++) {
                double target = start + (i + 0.5) / count * width;
                double elevation = solveLowAngle(profile, launchSpeed, envelope, target);
                planned.add(new PlannedProbe(band, i, target, elevation));
            }
        }
        return planned;
    }

    /** Bisection on the rising (low-angle) branch between the lowest usable elevation and the peak. */
    private static double solveLowAngle(BallisticProfile profile, double speed, Envelope envelope, double target) {
        double lo = envelope.minElevation();
        double hi = envelope.peakElevation();
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2.0;
            double range = Ballistics.rangeToAltitude(profile, speed, mid, envelope.altitude());
            if (range < target) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2.0;
    }
}
