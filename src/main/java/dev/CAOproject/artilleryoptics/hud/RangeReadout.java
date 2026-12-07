// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.hud;

/** Text of the rangefinder. Unknown is "----", never zero and never a guessed number. */
public final class RangeReadout {
    /** Sanity bound for the client raycast only. It is not a displayed or enforced maximum: the ray is limited by what the client has loaded. */
    public static final double RAYCAST_LIMIT = 8192.0;
    public static final String UNKNOWN = "----";

    private RangeReadout() {}

    /** A distance in blocks, or UNKNOWN when it is NaN, negative or infinite. There is no maximum range. */
    public static String format(double blocks) {
        if (Double.isNaN(blocks) || Double.isInfinite(blocks) || blocks < 0.0) return UNKNOWN;
        return Long.toString(Math.round(blocks));
    }

    public static boolean known(double blocks) {
        return !format(blocks).equals(UNKNOWN);
    }
}
