// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import java.util.ArrayList;
import java.util.List;

/** Text of a {@link SolveResult} for the debug command (and later the HUD). Pure. Unknown is "--", never zero. */
public final class SolutionFormat {
    private SolutionFormat() {}

    private static String blocks(double v) { return Double.isNaN(v) ? "--" : String.format("%.1f", v); }

    /** Short lines for the overlay panel (about 30 characters each). Always ends with the certainty word: a solution is ESTIMATED, never observed. */
    public static List<String> compact(SolveResult r) {
        List<String> out = new ArrayList<>();
        out.add(String.format("DIST %s  BRG %05.1f  DY %+.0f", blocks(r.horizontalDistance()), r.bearingDegrees(), r.altitude()));
        switch (r.status()) {
            case MAY_BE_OOR -> {
                out.add("MAY BE OOR  EST MAX " + blocks(r.maxRange()));
                for (FiringSolution s : r.solutions()) {
                    out.add(String.format("BEST %.2f DEG  %.1f S  +/-%.1f", s.elevationDegrees(), s.flightSeconds(), s.lateralScatterBlocks()));
                }
                out.add("ESTIMATED");
            }
            case TOO_CLOSE -> out.add("TOO CLOSE  MIN " + blocks(r.minRange()));
            case NO_USABLE_ELEVATION -> out.add("NO USABLE ELEVATION");
            case INVALID_INPUT -> out.add("INVALID INPUT");
            case SOLVED -> {
                boolean high = false;
                for (FiringSolution s : r.solutions()) {
                    high |= s.branch() == FiringSolution.Branch.HIGH;
                    out.add(String.format("%s %.2f DEG  %.1f S  +/-%.1f", s.branch() == FiringSolution.Branch.LOW ? "LOW " : "HIGH",
                        s.elevationDegrees(), s.flightSeconds(), s.lateralScatterBlocks()));
                }
                if (!high) out.add("HIGH NONE (ELEVATION LIMIT)");
                out.add("ESTIMATED");
            }
        }
        return out;
    }

    public static List<String> lines(SolveResult r) {
        List<String> out = new ArrayList<>();
        String head = String.format("Target: distance %s, bearing %05.1f deg, %+.1f vs muzzle. Reach on that plane: %s to %s blocks.",
            blocks(r.horizontalDistance()), r.bearingDegrees(), r.altitude(), blocks(r.minRange()), blocks(r.maxRange()));
        out.add(head);
        switch (r.status()) {
            case MAY_BE_OOR -> {
                out.add("WARNING (MAY BE OOR): past the estimated reach for this charge and elevation limits. The shell may still land; this is only an estimate.");
                for (FiringSolution s : r.solutions()) {
                    out.add(String.format("BEST REACH: elevation %.2f deg, flight %.1f s (%.0f ticks)", s.elevationDegrees(), s.flightSeconds(), s.flightTicks()));
                }
            }
            case TOO_CLOSE -> out.add("TOO CLOSE: nearer than the lowest usable elevation can reach.");
            case NO_USABLE_ELEVATION -> out.add("NO USABLE ELEVATION: the cannon cannot reach that height plane within its limits (at least 1 degree).");
            case INVALID_INPUT -> out.add("INVALID INPUT: no launch speed, or the target is at the muzzle.");
            case SOLVED -> {
                for (FiringSolution s : r.solutions()) {
                    out.add(String.format("%s: elevation %.2f deg, flight %.1f s (%.0f ticks), scatter about +/-%.1f blocks sideways",
                        s.branch() == FiringSolution.Branch.LOW ? "LOW " : "HIGH", s.elevationDegrees(), s.flightSeconds(), s.flightTicks(),
                        s.lateralScatterBlocks()));
                }
                if (r.solutions().size() == 1 && r.solutions().get(0).branch() == FiringSolution.Branch.LOW) {
                    out.add("No high solution: the cannon's elevation limit cannot loft a shot that short.");
                }
                out.add("Estimate: mean trajectory of the loaded charge, no terrain in between, real shells scatter.");
            }
        }
        return out;
    }
}
