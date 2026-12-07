// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.solution;

import java.util.List;

/**
 * Result of solving for one target. {@code minRange} and {@code maxRange} are the nearest and farthest horizontal distances the cannon can
 * reach on the target's height plane with the loaded charge and its own elevation limits; NaN when there is no usable elevation.
 * A solution is an estimate: the mean trajectory of the loaded charge, without terrain in between and without the spread of real shells.
 */
public record SolveResult(Status status, double horizontalDistance, double bearingDegrees, double altitude, double minRange, double maxRange,
                          List<FiringSolution> solutions) {
    public enum Status { SOLVED, MAY_BE_OOR, TOO_CLOSE, NO_USABLE_ELEVATION, INVALID_INPUT }

    /** True when there is a usable elevation. MAY_BE_OOR counts: the estimate says the target is past the loaded charge's reach, but it is only a warning. */
    public boolean solved() { return status == Status.SOLVED || status == Status.MAY_BE_OOR; }
}
