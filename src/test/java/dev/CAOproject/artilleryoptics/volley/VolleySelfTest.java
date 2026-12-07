// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.volley;

import java.util.List;

import dev.CAOproject.artilleryoptics.punchcard.PunchCard;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.AbortPolicy;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.Plan;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.Readiness;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.Shot;

public final class VolleySelfTest {
    private VolleySelfTest() {}

    private static Shot ready(String id, double ticks) { return new Shot(id, Readiness.READY, ticks); }

    public static void main(String[] args) {
        List<Shot> three = List.of(ready("A", 400), ready("B", 250.4), ready("C", 320));

        Plan sim = VolleyPlanner.plan(three, PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL);
        check(sim.ok() && sim.scheduledCount() == 3, "simultaneous plans all");
        check(sim.slots().stream().allMatch(s -> s.fireTick() == 0), "everything fires at tick 0");
        check(Math.abs(sim.slots().get(0).impactTick() - 400) < 1e-9 && Math.abs(sim.slots().get(1).impactTick() - 250.4) < 1e-9, "impacts differ by flight time");

        Plan sync = VolleyPlanner.plan(three, PunchCard.Timing.SYNCHRONIZED_IMPACT, AbortPolicy.ABORT_ALL);
        check(sync.ok() && sync.slots().get(0).fireTick() == 0, "longest flight fires first");
        check(sync.slots().get(1).fireTick() == 150 && sync.slots().get(2).fireTick() == 80, "t_fire = t_impact - t_flight, rounded to ticks");
        check(sync.maxMeanErrorTicks() <= 0.5 + 1e-9, "rounding error at most half a tick");
        check(Math.abs(sync.slots().get(1).impactTick() - 400.4) < 1e-9, "mean impact of B");

        // Window: from the fastest possible shell to the slowest, never a point.
        VolleyPlanner.Slot a = sync.slots().get(0);
        check(a.impactEarliest() < 400 && a.impactLatest() > 400, "window brackets the mean impact");
        check(Math.abs(a.impactEarliest() - 400 / (8.50 / 8.00)) < 1e-9 && Math.abs(a.impactLatest() - 400 / (7.84 / 8.00)) < 1e-9, "window from recorded speeds");
        check(sync.windowTicks() > 0 && sync.windowStartTick() <= 400 && sync.windowEndTick() >= 400, "volley window");

        // Readiness: ABORT_ALL refuses and schedules nothing; SKIP_FAILED drops only the failed cannon.
        List<Shot> mixed = List.of(ready("A", 400), new Shot("B", Readiness.NOT_READY, 250), new Shot("C", Readiness.UNVERIFIED, 300), ready("D", 0));
        Plan abort = VolleyPlanner.plan(mixed, PunchCard.Timing.SYNCHRONIZED_IMPACT, AbortPolicy.ABORT_ALL);
        check(!abort.ok() && abort.scheduledCount() == 0 && abort.slots().size() == 4, "one failure aborts the volley");
        check(abort.slots().get(1).reason().equals("not ready") && abort.slots().get(2).reason().contains("verified") && abort.slots().get(3).reason().equals("no solution"), "reasons reported");
        Plan skip = VolleyPlanner.plan(mixed, PunchCard.Timing.SYNCHRONIZED_IMPACT, AbortPolicy.SKIP_FAILED);
        check(skip.ok() && skip.scheduledCount() == 1 && skip.slots().get(0).scheduled() && !skip.slots().get(1).scheduled(), "skip policy keeps only the ready cannon");
        check(VolleyPlanner.plan(List.of(new Shot("B", Readiness.NOT_READY, 1)), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.SKIP_FAILED).status() == VolleyPlanner.Status.REFUSED, "nothing fireable is refused");

        // Duplicates, empties, bad identities, limits.
        check(!VolleyPlanner.plan(List.of(ready("A", 100), ready("A", 200)), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL).ok(), "a cannon cannot fire twice");
        check(VolleyPlanner.plan(List.of(), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL).status() == VolleyPlanner.Status.EMPTY, "empty");
        check(!VolleyPlanner.plan(List.of(ready(" ", 100)), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL).ok(), "blank identity");
        check(!VolleyPlanner.plan(List.of(ready("A", 7000), ready("B", 100)), PunchCard.Timing.SYNCHRONIZED_IMPACT, AbortPolicy.ABORT_ALL).ok(), "delays beyond five minutes are refused");
        check(VolleyPlanner.plan(List.of(ready("A", 7000), ready("B", 100)), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL).ok(), "simultaneous has no delay limit");
        check(!VolleyPlanner.plan(List.of(ready("A", Double.NaN)), PunchCard.Timing.SIMULTANEOUS_FIRE, AbortPolicy.ABORT_ALL).ok(), "NaN flight time");
        System.out.println("Volley planner: all self-tests passed.");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
