// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sim;

/** Dependency-free smoke tests; run with tools/run-core-tests.sh. */
public final class SimulationSelfTest {
    private SimulationSelfTest() {}

    public static void main(String[] args) {
        testCbcIntegration();
        testDragModes();
        testSalvoAngles();
        testSalvoCapAndCooldown();
        testLevelRange();
        testNewSalvoReplacesResults();
        testEarlierSalvosKept();
        testMkVSalvo();
        testPlannedLaunch();
        testLandingDiagnostics();
        testCollisionStopsProbe();
        testUnloadedChunksStopProbe();
        System.out.println("Artillery Optics simulation core: all self-tests passed.");
    }

    private static void testCbcIntegration() {
        BallisticProfile profile = new BallisticProfile(-0.05, 0.0, false, 1, 1);
        Vec3d velocity = new Vec3d(0, 0, 10);
        Vec3d acceleration = CbcPhysics.forces(profile, velocity, 0);
        check(close(acceleration.y(), -0.05), "gravity must match CBC's default equation");
        Vec3d nextPosition = CbcPhysics.nextPosition(Vec3d.ZERO, velocity, acceleration);
        check(close(nextPosition.z(), 10), "horizontal movement integration");
        check(close(nextPosition.y(), -0.025), "half-acceleration position integration");
    }

    private static void testLevelRange() {
        // Constant acceleration is integrated exactly by p + v + a/2, so the vacuum range is analytic.
        BallisticProfile vacuum = new BallisticProfile(-0.05, 0.0, false, 1, 1);
        double expected = 8.0 * 8.0 * Math.sin(Math.toRadians(60.0)) / 0.05;
        check(Math.abs(Ballistics.levelRange(vacuum, 8.0, 30.0) - expected) < 1.0e-6, "vacuum level range");
        BallisticProfile draggy = new BallisticProfile(-0.05, 0.01, false, 1, 1);
        check(Ballistics.levelRange(draggy, 8.0, 30.0) < expected, "drag must shorten the range");
        check(Ballistics.levelRange(vacuum, 8.0, 0.0) < 0, "no range without upward launch");
    }

    private static void testDragModes() {
        Vec3d velocity = new Vec3d(0, 0, 10);
        BallisticProfile linear = new BallisticProfile(0, 0.01, false, 1, 1);
        BallisticProfile quadratic = new BallisticProfile(0, 0.01, true, 1, 1);
        double linearDrag = -CbcPhysics.forces(linear, velocity, 0).z();
        double quadraticDrag = -CbcPhysics.forces(quadratic, velocity, 0).z();
        check(close(linearDrag, 0.1), "linear drag equation");
        check(close(quadraticDrag, 1.0), "quadratic drag equation");
    }

    private static void testSalvoAngles() {
        ProbeSalvoManager manager = new ProbeSalvoManager(
            new ProbeSettings(100, 10000, 10, 16, 32, 100, 20));
        ProbeInput input = new ProbeInput("overworld:0,0,0", Vec3d.ZERO,
            new Vec3d(0, 0, 1), 10, new BallisticProfile(0, 0, false, 1, 1));
        check(manager.launchSalvo(input, 5, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED,
            "five-angle salvo launch");
        var probes = manager.probes(input.mountKey());
        check(probes.size() == 5, "five probes created");
        for (int i = 1; i < probes.size(); i++) {
            check(probes.get(i).velocity().y() > probes.get(i - 1).velocity().y(),
                "probe elevation offsets must increase monotonically");
        }
    }

    private static void testSalvoCapAndCooldown() {
        ProbeSettings settings = new ProbeSettings(10, 10_000, 4, 16, 32, 100, 20);
        ProbeSalvoManager manager = new ProbeSalvoManager(settings);
        ProbeWorld emptyWorld = new EmptyWorld();
        BallisticProfile profile = new BallisticProfile(-0.05, 0, false, 1, 1);
        ProbeInput input = new ProbeInput("overworld:1,2,3", Vec3d.ZERO,
            new Vec3d(0, 0, 1), 2, profile);
        check(manager.launchSalvo(input, 5, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "first salvo");
        check(manager.activeCount("overworld:1,2,3") == 5, "five probes active");
        check(manager.launchSalvo(input, 1, 1) == ProbeSalvoManager.LaunchResult.COOLDOWN, "cooldown enforced");
        for (int tick = 1; tick <= 11; tick++) manager.tick(emptyWorld, tick);
        check(manager.activeCount("overworld:1,2,3") == 0, "flight time limit ends probes");
    }

    private static void testNewSalvoReplacesResults() {
        ProbeSettings settings = new ProbeSettings(10, 10_000, 4, 16, 32, 5, 1000);
        ProbeSalvoManager manager = new ProbeSalvoManager(settings);
        ProbeWorld world = new EmptyWorld();
        BallisticProfile profile = new BallisticProfile(-0.05, 0, false, 1, 1);
        String key = "overworld:9,9,9";
        ProbeInput input = new ProbeInput(key, Vec3d.ZERO, new Vec3d(0, 0, 1), 2, profile);
        check(manager.launchSalvo(input, 5, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "first salvo");
        long v1 = manager.version(key);
        int firstSalvo = manager.salvo(key).salvoId();
        for (int tick = 1; tick <= 12; tick++) manager.tick(world, tick);
        check(manager.activeCount(key) == 0, "first salvo finished");
        check(manager.probes(key).size() == 5, "finished results are kept until replaced or expired");
        check(manager.version(key) > v1, "version changes when probes finish");
        check(manager.probes(key).get(0).path().size() > 2, "probes record their path");
        check(manager.launchSalvo(input, 5, 20) == ProbeSalvoManager.LaunchResult.LAUNCHED, "second salvo after cooldown");
        check(manager.probes(key).size() == 10, "earlier results are kept, not wiped");
        check(manager.salvo(key).salvoId() == firstSalvo + 1, "salvo id advances");
        check(manager.probes(key).stream().filter(probe -> probe.salvoId() == firstSalvo).count() == 5
            && manager.probes(key).stream().filter(probe -> probe.salvoId() == firstSalvo + 1).count() == 5, "each probe knows its salvo");
        ProbeSettings shortLived = new ProbeSettings(10, 10_000, 4, 16, 32, 5, 20);
        ProbeSalvoManager expiring = new ProbeSalvoManager(shortLived);
        java.util.List<String> log = new java.util.ArrayList<>();
        expiring.setEventLog(log::add);
        expiring.launchSalvo(input, 3, 0);
        for (int tick = 1; tick <= 60; tick++) expiring.tick(world, tick);
        check(expiring.probes(key).isEmpty() && expiring.salvo(key) == null, "results expire after retention");
        check(log.stream().anyMatch(line -> line.contains("launched")), "launch is logged");
        check(log.stream().anyMatch(line -> line.contains("finished")), "probe finish is logged");
        check(log.stream().anyMatch(line -> line.contains("results expired")), "expiry is logged");
    }

    private static void testEarlierSalvosKept() {
        ProbeSalvoManager manager = new ProbeSalvoManager(new ProbeSettings(10, 10_000, 4, 16, 32, 5, Integer.MAX_VALUE));
        ProbeWorld world = new EmptyWorld();
        BallisticProfile profile = new BallisticProfile(-0.05, 0, false, 1, 1);
        String key = "overworld:4,4,4";
        ProbeInput input = new ProbeInput(key, Vec3d.ZERO, new Vec3d(0, 0, 1), 2, profile);
        java.util.List<String> log = new java.util.ArrayList<>();
        manager.setEventLog(log::add);
        long tick = 0;
        java.util.List<Integer> ids = new java.util.ArrayList<>();
        for (int salvo = 0; salvo < 5; salvo++) {
            check(manager.launchSalvo(input, 5, tick) == ProbeSalvoManager.LaunchResult.LAUNCHED, "salvo " + salvo);
            ids.add(manager.salvo(key).salvoId());
            for (int i = 0; i < 15; i++) manager.tick(world, ++tick);
            tick += 10;
        }
        check(manager.salvos(key).size() == ProbeSalvoManager.MAX_SALVOS_KEPT, "only the last " + ProbeSalvoManager.MAX_SALVOS_KEPT + " salvos are held");
        check(manager.probes(key).size() == 5 * ProbeSalvoManager.MAX_SALVOS_KEPT, "their probes are all kept: " + manager.probes(key).size());
        check(manager.probes(key).stream().noneMatch(p -> p.salvoId() == ids.get(0) || p.salvoId() == ids.get(1)),
            "the two oldest salvos were dropped, and only those");
        check(manager.probes(key).stream().allMatch(p -> p.salvoId() >= ids.get(2)), "the three newest remain");
        check(manager.salvos(key).get(2).salvoId() == manager.salvo(key).salvoId(), "the newest salvo is last");
        check(log.stream().anyMatch(l -> l.contains("earlier probe(s) kept") && l.contains("dropped")), "the launch log says what was kept and dropped");

        ProbeSalvoManager.SalvoInfo a = new ProbeSalvoManager.SalvoInfo(1, new Vec3d(0, 70, 0), new Vec3d(0, 0.5, 1), 0);
        check(a.sameFrameAs(new ProbeSalvoManager.SalvoInfo(2, new Vec3d(1, 70, 1), new Vec3d(0.02, 0.9, 1), 5)), "same muzzle and heading share a plane");
        check(!a.sameFrameAs(new ProbeSalvoManager.SalvoInfo(3, new Vec3d(0, 70, 0), new Vec3d(0.1, 0.5, 1), 5)), "a heading 5.7 degrees off does not");
        check(!a.sameFrameAs(new ProbeSalvoManager.SalvoInfo(4, new Vec3d(10, 70, 0), new Vec3d(0, 0.5, 1), 5)), "a muzzle 10 blocks away does not");
        check(!a.sameFrameAs(new ProbeSalvoManager.SalvoInfo(5, new Vec3d(0, 70, 0), new Vec3d(0, 1, 0), 5)), "a vertical bore has no heading");
    }

    private static void testMkVSalvo() {
        ProbeSalvoManager manager = new ProbeSalvoManager(ProbeSettings.defaults());
        BallisticProfile profile = new BallisticProfile(-0.05, 0.01, false, 1, 1);
        ProbeInput input = new ProbeInput("overworld:1,1,1", Vec3d.ZERO, new Vec3d(0, 0.3, 1), 8, profile);
        check(manager.launchSalvo(input, 31, 0) == ProbeSalvoManager.LaunchResult.INVALID_COUNT, "31 probes is too many");
        check(manager.launchSalvo(input, 30, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "a full Heaven's Fury salvo launches");
        check(manager.activeCount("overworld:1,1,1") == 30, "thirty probes in flight");
        check(manager.launchSalvo(input, 1, 0) == ProbeSalvoManager.LaunchResult.ACTIVE_LIMIT, "no more than thirty at once");
        double previous = -1000;
        for (ProbeFlight probe : manager.probes("overworld:1,1,1")) {
            check(probe.launchElevationDegrees() > previous, "launch elevations ascend across the fan");
            previous = probe.launchElevationDegrees();
        }
        check(ProbeSettings.defaults().cooldownTicks() == 0, "the magazine, not a mount cooldown, limits launches");
    }

    private static void testPlannedLaunch() {
        ProbeSalvoManager manager = new ProbeSalvoManager(ProbeSettings.defaults());
        BallisticProfile profile = new BallisticProfile(-0.05, 0.01, false, 1, 1);
        // Bore pitched up 40 degrees toward +z; planned elevations are absolute, not offsets from the bore.
        ProbeInput input = new ProbeInput("overworld:2,2,2", Vec3d.ZERO,
            new Vec3d(0, Math.sin(Math.toRadians(40)), Math.cos(Math.toRadians(40))), 8, profile);
        double[] elevations = {3.0, 10.0, 22.5, 41.0};
        int[] bands = {0, 1, 2, 4};
        check(manager.launchPlanned(input, elevations, bands, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "planned launch");
        java.util.List<ProbeFlight> probes = manager.probes("overworld:2,2,2");
        check(probes.size() == 4, "one probe per planned elevation");
        for (int i = 0; i < 4; i++) {
            check(Math.abs(probes.get(i).launchElevationDegrees() - elevations[i]) < 1.0e-9, "absolute elevation " + elevations[i]);
            check(probes.get(i).band() == bands[i], "band tag kept");
        }
        check(manager.launchPlanned(input, new double[0], new int[0], 1) == ProbeSalvoManager.LaunchResult.INVALID_COUNT, "empty plan");
        check(manager.launchPlanned(input, new double[] {5.0}, new int[] {0, 1}, 1) == ProbeSalvoManager.LaunchResult.INVALID_COUNT,
            "mismatched arrays");
        ProbeInput straightUp = new ProbeInput("overworld:3,3,3", Vec3d.ZERO, new Vec3d(0, 1, 0), 8, profile);
        check(manager.launchPlanned(straightUp, new double[] {5.0}, new int[] {0}, 0) == ProbeSalvoManager.LaunchResult.INVALID_COUNT,
            "a vertical bore has no heading to plan along");
        check(ProbeSettings.defaults().resultRetentionTicks() == Integer.MAX_VALUE, "results stay until the next salvo");
    }

    /** A flat ground at y == 0 with the muzzle 6 blocks above it. */
    private static final class FlatGround implements ProbeWorld {
        @Override public boolean isLoaded(Vec3d position) { return true; }
        @Override public TraceResult traceBlocks(Vec3d start, Vec3d end) {
            if (start.y() > 0 && end.y() <= 0) {
                double t = start.y() / (start.y() - end.y());
                return TraceResult.hit(start.add(end.subtract(start).multiply(t)), "minecraft:stone");
            }
            return TraceResult.miss();
        }
        @Override public double fluidDragAt(Vec3d position) { return 0; }
    }

    private static void testLandingDiagnostics() {
        ProbeSalvoManager manager = new ProbeSalvoManager(ProbeSettings.defaults());
        java.util.List<String> log = new java.util.ArrayList<>();
        manager.setEventLog(log::add);
        BallisticProfile profile = new BallisticProfile(-0.05, 0.0, false, 1, 1);
        ProbeInput input = new ProbeInput("overworld:5,5,5", new Vec3d(10, 6, 20), new Vec3d(0, 0.5, 1), 8, profile);
        check(manager.launchPlanned(input, new double[] {10.0, 20.0}, new int[] {0, 1}, new double[] {100.0, 300.0}, 0)
            == ProbeSalvoManager.LaunchResult.LAUNCHED, "banded launch with intended ranges");
        for (long tick = 1; tick <= 300; tick++) manager.tick(new FlatGround(), tick);
        long detailed = log.stream().filter(l -> l.contains("finished") && l.contains("band=") && l.contains("target=")
            && l.contains("landed=") && l.contains("error=")).count();
        check(detailed == 2, "each landing logs its band, intended range, landing and error: " + log);
        check(log.stream().anyMatch(l -> l.contains("band=1 target=300.0")), "the intended range is the one that was planned");
        // The landing is measured along the heading from the muzzle, so the error is landed minus intended.
        String line = log.stream().filter(l -> l.contains("band=0")).findFirst().orElseThrow();
        double landed = Double.parseDouble(line.substring(line.indexOf("landed=") + 7, line.indexOf(" error=")));
        check(landed > 100.0, "a muzzle 6 blocks above the plane lands beyond the level-ground range (" + landed + ")");
        // Legacy launches carry no band detail.
        ProbeSalvoManager legacy = new ProbeSalvoManager(ProbeSettings.defaults());
        java.util.List<String> legacyLog = new java.util.ArrayList<>();
        legacy.setEventLog(legacyLog::add);
        legacy.launchSalvo(input, 2, 0);
        for (long tick = 1; tick <= 300; tick++) legacy.tick(new FlatGround(), tick);
        check(legacyLog.stream().noneMatch(l -> l.contains("band=")), "legacy fan probes log no band");
        check(manager.launchPlanned(input, new double[] {5.0}, new int[] {0}, new double[] {1.0, 2.0}, 400)
            == ProbeSalvoManager.LaunchResult.INVALID_COUNT, "mismatched target array");
    }

    private static void testCollisionStopsProbe() {
        ProbeSettings settings = new ProbeSettings(20, 1000, 1, 16, 32, 20, 20);
        ProbeFlight probe = new ProbeFlight(1, Vec3d.ZERO, new Vec3d(0, 0, 2),
            new BallisticProfile(0, 0, false, 1, 1), settings);
        ProbeWorld wall = new EmptyWorld() {
            @Override public TraceResult traceBlocks(Vec3d start, Vec3d end) {
                if (start.z() < 3 && end.z() >= 3) return TraceResult.hit(new Vec3d(0, 0, 3), "minecraft:stone");
                return TraceResult.miss();
            }
        };
        probe.tick(wall, 1);
        probe.tick(wall, 2);
        check(probe.status() == ProbeFlight.Status.IMPACTED, "probe must stop at terrain");
    }

    private static void testUnloadedChunksStopProbe() {
        ProbeSettings settings = new ProbeSettings(20, 1000, 1, 16, 32, 20, 20);
        ProbeFlight probe = new ProbeFlight(1, Vec3d.ZERO, new Vec3d(0, 0, 2),
            new BallisticProfile(0, 0, false, 1, 1), settings);
        ProbeWorld unloaded = new EmptyWorld() {
            @Override public TraceResult traceBlocks(Vec3d start, Vec3d end) { return TraceResult.unloaded(); }
        };
        probe.tick(unloaded, 1);
        check(probe.status() == ProbeFlight.Status.UNLOADED_BOUNDARY, "must not cross unloaded terrain");
    }

    private static boolean close(double a, double b) { return Math.abs(a - b) < 1.0e-9; }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static class EmptyWorld implements ProbeWorld {
        @Override public boolean isLoaded(Vec3d position) { return true; }
        @Override public TraceResult traceBlocks(Vec3d start, Vec3d end) { return TraceResult.miss(); }
        @Override public double fluidDragAt(Vec3d position) { return 0; }
    }
}
