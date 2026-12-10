// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import java.util.Locale;

/**
 * Words for the Coordinator map's rotation status: how far a turning cannon still has to go and what it is doing. Pure text and
 * arithmetic, unit-tested in map/MapSelfTest. State numbers are those of the server's RotationService.
 */
public final class RotationReadout {
    public static final int TURNING = 0;
    public static final int WAITING_POWER = 1;
    public static final int HELD = 2;

    private RotationReadout() {}

    /** The larger of the two remaining angles in degrees, or NaN when neither is known yet (before the first tick of the order). */
    public static double remaining(double bearingError, double elevationError) {
        boolean b = !Double.isNaN(bearingError);
        boolean e = !Double.isNaN(elevationError);
        if (!b && !e) return Double.NaN;
        if (!b) return Math.abs(elevationError);
        if (!e) return Math.abs(bearingError);
        return Math.max(Math.abs(bearingError), Math.abs(elevationError));
    }

    /** Short label next to the cannon on the map. */
    public static String label(int state, double remainingDegrees, boolean fireOnArrival) {
        String tail = fireOnArrival ? " > FIRE" : "";
        return switch (state) {
            case WAITING_POWER -> "NO POWER" + tail;
            case HELD -> "HELD" + tail;
            default -> (Double.isNaN(remainingDegrees) ? "TURN --" : String.format(Locale.ROOT, "TURN %.1f", remainingDegrees)) + tail;
        };
    }

    /** Full wording for the side panel. */
    public static String stateText(int state) {
        return switch (state) {
            case WAITING_POWER -> "WAITING FOR KINETIC POWER";
            case HELD -> "HELD: CANNON NOT AVAILABLE";
            default -> "TURNING";
        };
    }

    /** A signed angle error for the side panel, with a sign so the direction of the remaining turn is readable; "--" when unknown. */
    public static String signed(double degrees) {
        return Double.isNaN(degrees) ? "--" : String.format(Locale.ROOT, "%+.1f", degrees);
    }
}
