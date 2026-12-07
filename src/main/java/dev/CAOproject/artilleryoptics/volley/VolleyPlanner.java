// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.volley;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.CAOproject.artilleryoptics.punchcard.PunchCard;

/**
 * Timing for a coordinated volley (M12), pure. Given one solved shot per cannon (its flight time) it schedules the fire times:
 * SIMULTANEOUS_FIRE fires everything at tick 0; SYNCHRONIZED_IMPACT fires the longest flight at tick 0 and every other cannon
 * {@code longest - own} ticks later, so the mean impacts coincide ({@code t_fire = t_impact - t_flight}). Real shells scatter in speed
 * (recorded 7.84 to 8.50 b/t for a nominal 8.00), so the plan reports an impact WINDOW, not a point.
 *
 * Rules: a cannon appears at most once; a cannon that is not ready is never scheduled and its command is never queued; an unverifiable
 * state counts as not ready; the plan is volatile (nothing here is persisted); and one cannon failing either aborts the whole volley
 * (ABORT_ALL) or only itself (SKIP_FAILED, the default in volley.json). CBC's own firing checks are not replaced: this only decides WHEN to ask.
 */
public final class VolleyPlanner {
    /** Fastest and slowest shell speed relative to nominal, from the recorded 7.84 and 8.50 against 8.00. */
    public static final double SPEED_MIN_FACTOR = 7.84 / 8.00;
    public static final double SPEED_MAX_FACTOR = 8.50 / 8.00;
    /** A volley is not held longer than five minutes. */
    public static final int MAX_DELAY_TICKS = 6000;
    public static final int MAX_CANNONS = 256;

    public enum AbortPolicy { ABORT_ALL, SKIP_FAILED }

    public enum Readiness { READY, NOT_READY, UNVERIFIED }

    public enum Status { PLANNED, EMPTY, REFUSED }

    /** One cannon's shot: its identity string, readiness, and the solved flight time in ticks (NaN or not positive = no solution). */
    public record Shot(String cannon, Readiness readiness, double flightTicks) {}

    public record Slot(String cannon, boolean scheduled, String reason, int fireTick, double impactTick, double impactEarliest,
                       double impactLatest) {}

    public record Plan(Status status, String message, PunchCard.Timing timing, AbortPolicy policy, List<Slot> slots,
                       double windowStartTick, double windowEndTick, double maxMeanErrorTicks) {
        public int scheduledCount() { return (int) slots.stream().filter(Slot::scheduled).count(); }
        public boolean ok() { return status == Status.PLANNED; }
        /** Width of the impact window in ticks (NaN when nothing is scheduled). */
        public double windowTicks() { return windowEndTick - windowStartTick; }
    }

    private VolleyPlanner() {}

    public static Plan plan(List<Shot> shots, PunchCard.Timing timing, AbortPolicy policy) {
        if (shots == null || shots.isEmpty()) return refused(Status.EMPTY, "no cannons selected", timing, policy);
        if (shots.size() > MAX_CANNONS) return refused(Status.REFUSED, "too many cannons (max " + MAX_CANNONS + ")", timing, policy);
        Set<String> seen = new HashSet<>();
        for (Shot s : shots) {
            if (s.cannon() == null || s.cannon().isBlank()) return refused(Status.REFUSED, "a shot has no cannon identity", timing, policy);
            if (!seen.add(s.cannon())) return refused(Status.REFUSED, "cannon listed twice: " + s.cannon(), timing, policy);
        }

        // Which shots can be scheduled at all.
        List<String> reasons = new ArrayList<>();
        boolean[] usable = new boolean[shots.size()];
        for (int i = 0; i < shots.size(); i++) {
            Shot s = shots.get(i);
            String why = null;
            if (s.readiness() == Readiness.NOT_READY) why = "not ready";
            else if (s.readiness() == Readiness.UNVERIFIED) why = "state cannot be verified";
            else if (!(s.flightTicks() > 0.0) || !Double.isFinite(s.flightTicks())) why = "no solution";
            reasons.add(why);
            usable[i] = why == null;
        }
        boolean anyFailed = false;
        for (boolean u : usable) anyFailed |= !u;
        if (anyFailed && policy == AbortPolicy.ABORT_ALL) {
            List<Slot> slots = new ArrayList<>();
            for (int i = 0; i < shots.size(); i++) {
                slots.add(new Slot(shots.get(i).cannon(), false, reasons.get(i) == null ? "volley aborted" : reasons.get(i), -1, Double.NaN, Double.NaN, Double.NaN));
            }
            return new Plan(Status.REFUSED, "volley aborted: not every cannon can fire", timing, policy, slots, Double.NaN, Double.NaN, Double.NaN);
        }

        double longest = 0.0;
        int count = 0;
        for (int i = 0; i < shots.size(); i++) {
            if (!usable[i]) continue;
            longest = Math.max(longest, shots.get(i).flightTicks());
            count++;
        }
        if (count == 0) return refused(Status.REFUSED, "no cannon can fire", timing, policy);

        List<Slot> slots = new ArrayList<>();
        double windowStart = Double.POSITIVE_INFINITY;
        double windowEnd = Double.NEGATIVE_INFINITY;
        double maxError = 0.0;
        for (int i = 0; i < shots.size(); i++) {
            Shot s = shots.get(i);
            if (!usable[i]) {
                slots.add(new Slot(s.cannon(), false, reasons.get(i), -1, Double.NaN, Double.NaN, Double.NaN));
                continue;
            }
            double exactDelay = timing == PunchCard.Timing.SYNCHRONIZED_IMPACT ? longest - s.flightTicks() : 0.0;
            int fireTick = (int) Math.round(exactDelay);
            if (fireTick > MAX_DELAY_TICKS) {
                return refused(Status.REFUSED, "flight times differ by more than " + (MAX_DELAY_TICKS / 20) + " s: " + s.cannon(), timing, policy);
            }
            double impact = fireTick + s.flightTicks();
            double earliest = fireTick + s.flightTicks() / SPEED_MAX_FACTOR;
            double latest = fireTick + s.flightTicks() / SPEED_MIN_FACTOR;
            windowStart = Math.min(windowStart, earliest);
            windowEnd = Math.max(windowEnd, latest);
            if (timing == PunchCard.Timing.SYNCHRONIZED_IMPACT) maxError = Math.max(maxError, Math.abs(impact - longest));
            slots.add(new Slot(s.cannon(), true, null, fireTick, impact, earliest, latest));
        }
        String message = count + " of " + shots.size() + " cannons scheduled";
        return new Plan(Status.PLANNED, message, timing, policy, slots, windowStart, windowEnd, maxError);
    }

    private static Plan refused(Status status, String message, PunchCard.Timing timing, AbortPolicy policy) {
        return new Plan(status, message, timing, policy, List.of(), Double.NaN, Double.NaN, Double.NaN);
    }
}
