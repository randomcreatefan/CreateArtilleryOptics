// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter;

import java.util.UUID;

import dev.CAOproject.artilleryoptics.coordinator.CoordinatorRegistry;

public final class SpotterSelfTest {
    private SpotterSelfTest() {}

    private static final UUID P = new UUID(5, 5);
    private static final String OW = "minecraft:overworld";

    public static void main(String[] args) {
        testObservationLog();
        testMarkers();
        testConfidence();
        testCooldown();
        testBinding();
        System.out.println("Spotter core: all self-tests passed.");
    }

    private static SpotterObservation obs(int n) {
        return new SpotterObservation("S1", P, OW, n, 64, n, n, 1000L * n, 100, 10, 1000);
    }

    private static DeploymentMarker marker(int n, long wall) {
        return new DeploymentMarker(P, OW, n, 64, n, wall, "S1", n);
    }

    private static void testObservationLog() {
        SpotterLog log = new SpotterLog();
        for (int i = 0; i < 250; i++) log.record(obs(i), marker(i, 0));
        check(log.observations().size() == SpotterLog.MAX_OBSERVATIONS, "200 observations are kept");
        check(log.observations().get(0).tick() == 50 && log.observations().get(199).tick() == 249, "the oldest 50 were dropped, oldest first");
        check(log.observations() != log.observations(), "callers get copies");
    }

    private static void testMarkers() {
        SpotterLog log = new SpotterLog();
        long hour = SpotterLog.MARKER_LIFETIME_MILLIS;
        log.record(obs(1), marker(1, 0));
        log.record(obs(2), marker(2, 10 * 60 * 1000L));
        check(log.activeMarkers(hour - 1).size() == 2, "both markers are active just before an hour");
        check(log.activeMarkers(hour).size() == 1, "the first expires at exactly 60 minutes of real time");
        check(log.activeMarkers(hour + 10 * 60 * 1000L).isEmpty(), "and the second ten minutes later");
        check(log.storedMarkers().size() == 2, "listing active markers removes nothing");
        check(log.expireMarkers(hour) == 1 && log.storedMarkers().size() == 1, "sweeping removes the expired one");
        check(log.observations().size() == 2, "expiry never deletes observations");

        SpotterLog manual = new SpotterLog();
        for (int i = 0; i < 4; i++) manual.record(obs(i), marker(i, 100 * i));
        check(manual.clearMarker(1, 1000) && manual.activeMarkers(1000).size() == 3, "clear one marker");
        check(manual.activeMarkers(1000).get(1).x() == 2, "the right one was cleared");
        check(!manual.clearMarker(9, 1000) && !manual.clearMarker(-1, 1000), "bad indices do nothing");
        check(manual.clearAllMarkers() == 3 && manual.activeMarkers(1000).isEmpty(), "clear all");
        check(manual.observations().size() == 4, "clearing markers never deletes the intelligence");

        SpotterLog restored = new SpotterLog();
        restored.restore(manual.observations(), java.util.List.of(marker(7, 5)));
        check(restored.observations().size() == 4 && restored.activeMarkers(10).size() == 1, "restore");
    }

    private static void testConfidence() {
        check(Math.abs(obs(1).confidence() - 0.99) < 1.0e-9, "coverage is the fraction of the sphere that was read");
        check(new SpotterObservation("S", P, OW, 0, 0, 0, 0, 0, 0, 0, 0).confidence() == 0.0, "an empty scan has no coverage");
        check(new SpotterObservation("S", P, OW, 0, 0, 0, 0, 0, 0, 500, 500).confidence() == 0.0, "an entirely unread sphere has zero coverage");
    }

    private static void testCooldown() {
        SpotterCooldown c = new SpotterCooldown();
        check(c.tryUse("S1", 0) && !c.tryUse("S1", 99) && c.remainingTicks("S1", 40) == 60, "five seconds between uses");
        check(c.tryUse("S1", 100), "usable again at tick 100");
        check(c.tryUse("S2", 1), "another Spotter is independent");
        check(c.remainingTicks("S3", 5) == 0, "a Spotter never used has no cooldown");
    }

    private static void testBinding() {
        CoordinatorRegistry reg = new CoordinatorRegistry();
        String a = reg.create(P).id();
        String b = reg.create(P).id();
        check(reg.bindSpotter(a, "S1") == CoordinatorRegistry.BindResult.BOUND && reg.spotterBinding("S1").equals(a), "bind");
        check(reg.bindSpotter(a, "S1") == CoordinatorRegistry.BindResult.ALREADY_BOUND, "binding twice changes nothing");
        check(reg.bindSpotter("nope", "S1") == CoordinatorRegistry.BindResult.UNKNOWN_COORDINATOR, "unknown Coordinator");
        reg.bindSpotter(a, "S2");
        check(reg.bindSpotter(b, "S1") == CoordinatorRegistry.BindResult.REBOUND, "rebinding moves the Spotter");
        check(reg.spotterBinding("S1").equals(b) && !reg.get(a).spotters().contains("S1") && reg.get(b).spotters().contains("S1"), "it is bound to exactly one Coordinator");
        check(reg.get(a).spotters().contains("S2"), "other Spotters are untouched");
        check(reg.spotterBinding("S9") == null, "an unbound Spotter has no Coordinator");
        for (int i = 0; i < 50; i++) reg.bindSpotter(a, "X" + i);
        check(reg.get(a).spotters().size() == 51, "many Spotters per Coordinator");
        check(reg.unbindSpotter("S2") && reg.spotterBinding("S2") == null && !reg.unbindSpotter("S2"), "unbind");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
