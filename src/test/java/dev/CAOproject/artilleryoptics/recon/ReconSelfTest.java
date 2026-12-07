// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import dev.CAOproject.artilleryoptics.sim.BallisticProfile;
import dev.CAOproject.artilleryoptics.util.CoordFormat;
import dev.CAOproject.artilleryoptics.sim.ProbeInput;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.ProbeSettings;
import dev.CAOproject.artilleryoptics.sim.ProbeWorld;
import dev.CAOproject.artilleryoptics.sim.Vec3d;

/** Tests for the Minecraft-free reconnaissance core (recon/, not recon/mc/). */
public final class ReconSelfTest {
    private ReconSelfTest() {}

    public static void main(String[] args) {
        testMedian();
        testSphereCountMatchesBruteForce();
        testSphereBoundaries();
        testSphereVisitsOnce();
        testSurfaceRules();
        testFlatGroundAgainstReference();
        testDeduplicationAndSeparateMedians();
        testUnbreakableExcludedFromHardnessMedian();
        testUnknownStaysUnknown();
        testStoreLifecycle();
        testCoordFormat();
        testColumnGrid();
        testTerrainMap();
        testTrackerWithRealManager();
        System.out.println("Recon core: all self-tests passed.");
    }

    // ----------------------------------------------------------------- helpers

    private static final Vec3d CENTERED = new Vec3d(0.5, 0.5, 0.5);

    private static double median(List<Double> values) {
        double[] sorted = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        if (sorted.length == 0) return Double.NaN;
        int mid = sorted.length / 2;
        return sorted.length % 2 == 1 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2.0;
    }

    private static boolean same(double a, double b) {
        return (Double.isNaN(a) && Double.isNaN(b)) || Math.abs(a - b) < 1.0e-9;
    }

    // ------------------------------------------------------------------- tests

    private static void testMedian() {
        check(Double.isNaN(Median.of(List.of())), "empty has no median");
        check(Median.of(List.of(5.0)) == 5.0, "single value");
        check(Median.of(List.of(3.0, 1.0, 2.0)) == 2.0, "odd count");
        check(Median.of(List.of(4.0, 1.0, 3.0, 2.0)) == 2.5, "even count averages the middle pair");
    }

    private static void testSphereCountMatchesBruteForce() {
        double[][] centers = {{0.5, 0.5, 0.5}, {0.0, 0.0, 0.0}, {12.37, -4.91, 100.2}, {-0.001, 64.999, -7.5}};
        for (double[] c : centers) {
            Vec3d center = new Vec3d(c[0], c[1], c[2]);
            int expected = 0;
            int bx = (int) Math.floor(c[0]);
            int by = (int) Math.floor(c[1]);
            int bz = (int) Math.floor(c[2]);
            for (int x = bx - 15; x <= bx + 15; x++) {
                for (int y = by - 15; y <= by + 15; y++) {
                    for (int z = bz - 15; z <= bz + 15; z++) {
                        double d = Math.sqrt(Math.pow(x + 0.5 - c[0], 2) + Math.pow(y + 0.5 - c[1], 2) + Math.pow(z + 0.5 - c[2], 2));
                        if (d <= 10.0) expected++;
                    }
                }
            }
            check(SphereGeometry.countBlocks(center, 10.0) == expected, "sphere count at " + center);
        }
        // Lattice points of a radius-10 sphere centred on a block: a well-known value.
        check(SphereGeometry.countBlocks(CENTERED, 10.0) == 4169, "4169 blocks for a block-centred radius-10 sphere");
        check(SphereGeometry.countBlocks(CENTERED, 0.0) == 0, "zero radius has no blocks");
        check(SphereGeometry.countBlocks(CENTERED, -3.0) == 0, "negative radius has no blocks");
    }

    private static void testSphereBoundaries() {
        check(SphereGeometry.contains(CENTERED, 10.0, 10, 0, 0), "block exactly 10 away is included");
        check(!SphereGeometry.contains(CENTERED, 10.0, 11, 0, 0), "block 11 away is excluded");
        check(!SphereGeometry.contains(CENTERED, 10.0, 10, 1, 0), "block at sqrt(101) is excluded");
        Vec3d nudgedWest = new Vec3d(0.4999, 0.5, 0.5);
        check(!SphereGeometry.contains(nudgedWest, 10.0, 10, 0, 0), "just beyond 10 on one side is excluded");
        check(SphereGeometry.contains(nudgedWest, 10.0, -10, 0, 0), "just inside 10 on the other side is included");
        // Symmetry about a block centre.
        for (int x = -10; x <= 10; x++) {
            for (int y = -10; y <= 10; y++) {
                for (int z = -10; z <= 10; z++) {
                    check(SphereGeometry.contains(CENTERED, 10.0, x, y, z) == SphereGeometry.contains(CENTERED, 10.0, -x, -y, -z),
                        "central symmetry");
                }
            }
        }
    }

    private static void testSphereVisitsOnce() {
        List<String> seen = new ArrayList<>();
        SphereGeometry.forEachBlock(new Vec3d(3.3, -2.2, 9.9), 4.0, (x, y, z) -> seen.add(x + "," + y + "," + z));
        check(seen.size() == new TreeSet<>(seen).size(), "no block visited twice");
        for (String s : seen) {
            String[] p = s.split(",");
            check(SphereGeometry.contains(new Vec3d(3.3, -2.2, 9.9), 4.0, Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                Integer.parseInt(p[2])), "every visited block is inside");
        }
    }

    private static void testSurfaceRules() {
        // Fully solid world: nothing is exposed.
        SphereScan solid = ReconCollector.collect((x, y, z) -> BlockCell.solid("stone", 1.5, 6.0), CENTERED, 10.0);
        check(solid.surfaceBlocks() == 0 && solid.blockTypes().isEmpty(), "an enclosed solid mass has no surface");
        check(Double.isNaN(solid.medianHardness()), "no surface means no median, not zero");
        check(solid.totalBlocks() == 4169 && solid.unknownBlocks() == 0, "all 4169 positions examined");

        // Fully open world: nothing to report.
        SphereScan open = ReconCollector.collect((x, y, z) -> BlockCell.OPEN, CENTERED, 10.0);
        check(open.surfaceBlocks() == 0 && open.blockTypes().isEmpty(), "open space has no surface");

        // Exposure from a neighbour OUTSIDE the sphere counts: solid everywhere except the plane x == 11.
        SphereScan edge = ReconCollector.collect(
            (x, y, z) -> x == 11 ? BlockCell.OPEN : BlockCell.solid("stone", 1.5, 6.0), CENTERED, 10.0);
        check(edge.surfaceBlocks() == 1, "only the block touching the open plane outside the sphere is a surface");

        // A block whose only non-solid neighbours are UNKNOWN is not reported.
        SphereScan hidden = ReconCollector.collect(
            (x, y, z) -> (x == 0 && y == 0 && z == 0) ? BlockCell.solid("stone", 1.5, 6.0) : BlockCell.UNKNOWN,
            CENTERED, 10.0);
        check(hidden.surfaceBlocks() == 0, "unknown neighbours are never treated as open");
        check(hidden.unknownBlocks() == hidden.totalBlocks() - 1, "everything else stays unknown");
    }

    /** Ground: grass on top at y == 0, stone below, air above. */
    private static BlockCell flatGround(int x, int y, int z) {
        if (y > 0) return BlockCell.OPEN;
        if (y == 0) return BlockCell.solid("minecraft:grass_block", 0.6, 0.6);
        return BlockCell.solid("minecraft:stone", 1.5, 6.0);
    }

    private static void testFlatGroundAgainstReference() {
        Vec3d center = new Vec3d(0.5, 3.5, 0.5);
        SphereScan scan = ReconCollector.collect(ReconSelfTest::flatGround, center, 10.0);
        int expectedSurface = 0;
        int expectedTotal = 0;
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                for (int y = -16; y <= 16; y++) {
                    double dx = x + 0.5 - center.x();
                    double dy = y + 0.5 - center.y();
                    double dz = z + 0.5 - center.z();
                    if (dx * dx + dy * dy + dz * dz > 100.0) continue;
                    expectedTotal++;
                    if (y == 0) expectedSurface++; // only the top layer touches air
                }
            }
        }
        check(scan.totalBlocks() == expectedTotal, "flat ground examines every position of the sphere");
        check(scan.surfaceBlocks() == expectedSurface, "only the grass layer is a surface (" + scan.surfaceBlocks() + ")");
        check(scan.blockTypes().equals(List.of("minecraft:grass_block")), "buried stone is not reported");
        check(same(scan.medianHardness(), 0.6) && same(scan.medianBlastResistance(), 0.6), "grass medians");
        check(Double.isNaN(scan.medianCbcToughness()) && Double.isNaN(scan.medianCbcHardness()),
            "values the source does not provide stay NaN");
    }

    private static void testDeduplicationAndSeparateMedians() {
        Vec3d center = new Vec3d(0.5, 3.5, 0.5);
        // Top layer: x < 0 stone, x >= 0 grass, plus one obsidian block at (0, 0, 0). Stone below everything.
        WorldView world = (x, y, z) -> {
            if (y > 0) return BlockCell.OPEN;
            if (y < 0) return BlockCell.solid("minecraft:bedrock_stub", 5.0, 5.0);
            if (x == 0 && z == 0) return BlockCell.solid("minecraft:obsidian", 50.0, 1200.0, 8.0, 3.0);
            return x < 0 ? BlockCell.solid("minecraft:stone", 1.5, 6.0) : BlockCell.solid("minecraft:grass_block", 0.6, 2.0);
        };
        SphereScan scan = ReconCollector.collect(world, center, 10.0);
        check(scan.blockTypes().equals(List.of("minecraft:grass_block", "minecraft:obsidian", "minecraft:stone")),
            "types are deduplicated and sorted, with no counts: " + scan.blockTypes());

        List<Double> hardness = new ArrayList<>();
        List<Double> blast = new ArrayList<>();
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                if (!SphereGeometry.contains(center, 10.0, x, 0, z)) continue;
                if (x == 0 && z == 0) { hardness.add(50.0); blast.add(1200.0); }
                else if (x < 0) { hardness.add(1.5); blast.add(6.0); }
                else { hardness.add(0.6); blast.add(2.0); }
            }
        }
        check(same(scan.medianHardness(), median(hardness)), "median hardness over the surface");
        check(same(scan.medianBlastResistance(), median(blast)), "median blast resistance over the surface");
        check(!same(scan.medianHardness(), scan.medianBlastResistance()),
            "hardness and blast resistance are separate values (" + scan.medianHardness() + " vs "
                + scan.medianBlastResistance() + ")");
        check(same(scan.medianCbcToughness(), 8.0) && same(scan.medianCbcHardness(), 3.0),
            "CBC values come only from blocks that provide them");
    }

    private static void testUnbreakableExcludedFromHardnessMedian() {
        Vec3d center = new Vec3d(0.5, 3.5, 0.5);
        WorldView world = (x, y, z) -> {
            if (y > 0) return BlockCell.OPEN;
            if (y < 0) return BlockCell.solid("minecraft:stone", 1.5, 6.0);
            return x >= 2 && x <= 3 ? BlockCell.solid("minecraft:bedrock", -1.0, 3_600_000.0)
                : BlockCell.solid("minecraft:stone", 1.5, 6.0);
        };
        SphereScan scan = ReconCollector.collect(world, center, 10.0);
        int bedrock = 0;
        for (int x = 2; x <= 3; x++) {
            for (int z = -12; z <= 12; z++) if (SphereGeometry.contains(center, 10.0, x, 0, z)) bedrock++;
        }
        check(scan.unbreakableBlocks() == bedrock && bedrock > 0, "unbreakable surface blocks are counted separately");
        check(same(scan.medianHardness(), 1.5), "unbreakable (-1) is not averaged into the hardness median");
        check(scan.blockTypes().contains("minecraft:bedrock"), "unbreakable blocks are still listed");
        check(scan.medianBlastResistance() == 6.0, "their blast resistance still participates");
    }

    private static void testUnknownStaysUnknown() {
        Vec3d center = new Vec3d(0.5, 3.5, 0.5);
        // Everything with x > 5 is unloaded.
        WorldView world = (x, y, z) -> x > 5 ? BlockCell.UNKNOWN : flatGround(x, y, z);
        SphereScan scan = ReconCollector.collect(world, center, 10.0);
        int expectedUnknown = 0;
        for (int x = -16; x <= 16; x++) {
            for (int y = -16; y <= 16; y++) {
                for (int z = -16; z <= 16; z++) {
                    if (SphereGeometry.contains(center, 10.0, x, y, z) && x > 5) expectedUnknown++;
                }
            }
        }
        check(scan.unknownBlocks() == expectedUnknown && expectedUnknown > 0, "unloaded positions are counted as unknown");
        check(scan.totalBlocks() > scan.unknownBlocks(), "known space is still reported");
        // Unknown cells are never counted as surface or as open space.
        SphereScan allKnown = ReconCollector.collect(ReconSelfTest::flatGround, center, 10.0);
        check(scan.surfaceBlocks() < allKnown.surfaceBlocks(), "surface in unloaded terrain is not invented");
    }

    private static SphereObservation observation(String key, int salvo, int probe, long tick) {
        SphereScan scan = new SphereScan(List.of("minecraft:stone"), 1.5, 6.0, Double.NaN, Double.NaN, 10, 0, 0, 100);
        return new SphereObservation(key, salvo, probe, new Vec3d(0, 0, 0), SphereObservation.RADIUS, tick, scan);
    }

    private static void testStoreLifecycle() {
        ReconStore store = new ReconStore();
        store.onSalvo("A", 1);
        store.onSalvo("B", 1);
        store.add(observation("A", 1, 2, 100));
        store.add(observation("A", 1, 1, 110));
        store.add(observation("B", 1, 3, 100));
        check(store.observations("A").size() == 2 && store.observations("B").size() == 1, "per-cannon storage");
        check(store.observations("A").get(0).probeId() == 1, "ordered by probe id");
        check(store.observations("A").get(0).mountKey().equals("A"), "observation keeps its cannon");

        long versionB = store.version("B");
        store.onSalvo("A", 1); // same salvo: nothing changes
        check(store.observations("A").size() == 2, "same salvo keeps observations");
        store.onSalvo("A", 2); // new salvo for A only
        check(store.observations("A").size() == 2, "a new salvo does not delete the cannon's earlier observations");
        check(store.observations("B").size() == 1 && store.version("B") == versionB, "other cannons are untouched");

        ReconStore timing = new ReconStore();
        SphereObservation o = observation("A", 1, 1, 1000);
        check(ReconStore.freshness(o, 1000 + ReconStore.LIVE_TICKS) == ReconStore.Freshness.LIVE, "live for 30 s");
        check(ReconStore.freshness(o, 1000 + ReconStore.LIVE_TICKS + 1) == ReconStore.Freshness.STALE, "stale after 30 s");
        timing.add(o);
        check(timing.expire(1000 + ReconStore.REMOVE_TICKS) == 0, "still held at exactly 5 minutes");
        check(timing.expire(1000 + ReconStore.REMOVE_TICKS + 1) == 1, "removed after 5 minutes");
        check(timing.observations("A").isEmpty(), "expired observation is gone");

        ReconStore wipe = new ReconStore();
        wipe.onSalvo("A", 1);
        wipe.add(observation("A", 1, 1, 0));
        wipe.add(observation("B", 1, 1, 0));
        wipe.clearAll();
        check(wipe.observations("A").isEmpty() && wipe.observations("B").isEmpty(), "clearAll removes every cannon's data");
        wipe.onSalvo("A", 1);
        wipe.add(observation("A", 1, 2, 0));
        check(wipe.observations("A").size() == 1, "a cleared store accepts new data");
    }

    private static SphereObservation scanned(String key, long tick, Vec3d center, WorldView world) {
        return new SphereObservation(key, 1, 1, center, SphereObservation.RADIUS, tick,
            ReconCollector.collect(world, center, SphereObservation.RADIUS));
    }

    private static void testColumnGrid() {
        Vec3d center = new Vec3d(0.5, 3.5, 0.5);
        SphereScan scan = ReconCollector.collect(ReconSelfTest::flatGround, center, 10.0);
        ColumnGrid grid = scan.columns();
        check(grid.sizeX() == 21 && grid.sizeZ() == 21 && grid.originX() == -10 && grid.originZ() == -10, "21 x 21 grid");
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean ground = SphereGeometry.contains(center, 10.0, x, 0, z);
                boolean touched = false;
                for (int y = -16; y <= 16; y++) touched |= SphereGeometry.contains(center, 10.0, x, y, z);
                int expected = ground ? 0 : touched ? ColumnGrid.NONE : ColumnGrid.UNKNOWN;
                check(grid.at(x, z) == expected, "column " + x + "," + z + " is " + grid.at(x, z) + ", expected " + expected);
            }
        }
        check(grid.at(500, 500) == ColumnGrid.UNKNOWN && !grid.covers(500, 500), "outside the grid is unknown");

        // A sphere that never reaches the ground must not claim any ground: nothing exposed is not "flat".
        SphereScan high = ReconCollector.collect(ReconSelfTest::flatGround, new Vec3d(0.5, 30.5, 0.5), 10.0);
        boolean anySurface = false;
        for (int v : high.columns().top()) anySurface |= v != ColumnGrid.NONE && v != ColumnGrid.UNKNOWN;
        check(!anySurface, "a sphere above the ground reports no surface, not a flat floor");

        // One unreadable cell makes its otherwise-empty column unknown, and only that column.
        SphereScan patch = ReconCollector.collect((x, y, z) -> (x == 2 && y == 8 && z == 2) ? BlockCell.UNKNOWN : BlockCell.OPEN,
            center, 10.0);
        check(patch.columns().at(2, 2) == ColumnGrid.UNKNOWN, "a column with an unreadable cell is unknown");
        check(patch.columns().at(2, 3) == ColumnGrid.NONE, "its neighbour is observed and empty");

        // Unloaded half-space.
        SphereScan half = ReconCollector.collect((x, y, z) -> x > 5 ? BlockCell.UNKNOWN : flatGround(x, y, z), center, 10.0);
        check(half.columns().at(8, 0) == ColumnGrid.UNKNOWN && half.columns().at(3, 0) == 0, "unloaded columns stay unknown");
    }

    private static void testTerrainMap() {
        // Ground at y == 0 for x < 20, y == 2 for x >= 20.
        WorldView terrace = (x, y, z) -> {
            int ground = x >= 20 ? 2 : 0;
            if (y > ground) return BlockCell.OPEN;
            return BlockCell.solid(y == ground ? "minecraft:grass_block" : "minecraft:stone", 0.6, 0.6);
        };
        TerrainMap map = new TerrainMap();
        map.add(scanned("A", 100, new Vec3d(0.5, 3.5, 0.5), terrace));
        map.add(scanned("A", 100, new Vec3d(30.5, 3.5, 0.5), terrace));
        check(map.column(0, 0).state() == TerrainMap.State.SURFACE && map.column(0, 0).topY() == 0, "first sphere surface");
        check(map.column(30, 0).state() == TerrainMap.State.SURFACE && map.column(30, 0).topY() == 2, "second sphere surface");
        check(map.column(15, 0).state() == TerrainMap.State.UNAVAILABLE, "ground between the spheres is unavailable, never flat");
        check(map.column(0, 40).state() == TerrainMap.State.UNAVAILABLE, "unobserved elsewhere");

        List<TerrainMap.Sample> line = map.profile(-5, 0, 35, 0, 5);
        check(line.size() == 9 && line.get(0).distance() == 0 && line.get(8).distance() == 40, "profile includes both ends");
        check(line.stream().anyMatch(s -> s.column().state() == TerrainMap.State.UNAVAILABLE), "the gap shows as unavailable");
        check(line.get(1).column().state() == TerrainMap.State.SURFACE, "observed samples show their surface");

        // Overlap: a newer sphere with different ground wins on the overlap only.
        WorldView raised = (x, y, z) -> y > 1 ? BlockCell.OPEN : BlockCell.solid("minecraft:dirt", 0.5, 0.5);
        map.add(scanned("A", 500, new Vec3d(6.5, 3.5, 0.5), raised));
        check(map.column(4, 0).topY() == 1 && map.column(4, 0).state() == TerrainMap.State.SURFACE, "newer observation wins the overlap");
        check(map.column(-8, 0).topY() == 0, "the older observation still covers its own area");

        // Rank rules with hand-made grids: a surface beats nothing-exposed, which beats unknown; unknown never erases.
        TerrainMap ranks = new TerrainMap();
        int[] unknown = {ColumnGrid.UNKNOWN};
        int[] none = {ColumnGrid.NONE};
        int[] surface = {7};
        ranks.add(manual(1, unknown));
        check(ranks.column(0, 0).state() == TerrainMap.State.UNKNOWN, "unknown is recorded as unknown");
        ranks.add(manual(2, none));
        check(ranks.column(0, 0).state() == TerrainMap.State.NO_SURFACE, "nothing-exposed beats unknown");
        ranks.add(manual(3, surface));
        ranks.add(manual(4, unknown));
        ranks.add(manual(5, none));
        check(ranks.column(0, 0).state() == TerrainMap.State.SURFACE && ranks.column(0, 0).topY() == 7,
            "a later unknown or empty observation does not erase a surface");

        TerrainMap.Column[][] radar = map.radar(-2, -2, 5);
        check(radar.length == 5 && radar[2][2].state() == TerrainMap.State.SURFACE, "radar grid around the origin");
    }

    private static SphereObservation manual(long tick, int[] top) {
        ColumnGrid grid = new ColumnGrid(0, 0, 1, 1, top);
        SphereScan scan = new SphereScan(List.of(), Double.NaN, Double.NaN, Double.NaN, Double.NaN, 0, 0, 0, 1, grid);
        return new SphereObservation("A", 1, 1, new Vec3d(0, 0, 0), SphereObservation.RADIUS, tick, scan);
    }

    private static void testCoordFormat() {
        check(CoordFormat.of(120).equals("120"), "positive coordinate");
        check(CoordFormat.of(-120).equals("M120"), "negative coordinate gets the M prefix");
        check(CoordFormat.of(-0.4).equals("0"), "values that round to zero have no prefix");
        check(CoordFormat.of(-0.6).equals("M1"), "rounding happens before the prefix");
        check(CoordFormat.of(0).equals("0"), "zero");
    }

    /** A flat world at y == 0 for the probe simulation. */
    private static final class GroundWorld implements ProbeWorld {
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

    private static void testTrackerWithRealManager() {
        ProbeSalvoManager manager = new ProbeSalvoManager(ProbeSettings.defaults());
        ReconStore store = new ReconStore();
        ReconTracker tracker = new ReconTracker();
        ProbeWorld world = new GroundWorld();
        BallisticProfile profile = new BallisticProfile(-0.05, 0.0, false, 1, 1);
        ProbeInput a = new ProbeInput("A", new Vec3d(0, 5, 0), new Vec3d(0, 0.1, 1), 2, profile);
        ProbeInput b = new ProbeInput("B", new Vec3d(50, 5, 0), new Vec3d(0, 0.1, 1), 2, profile);
        check(manager.launchSalvo(a, 5, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "salvo A");
        check(manager.launchSalvo(b, 3, 0) == ProbeSalvoManager.LaunchResult.LAUNCHED, "salvo B");

        List<ReconTracker.Landing> all = new ArrayList<>();
        for (long tick = 1; tick <= 300; tick++) {
            manager.tick(world, tick);
            all.addAll(tracker.poll(manager, store));
        }
        check(all.size() == 8, "every landing is reported: " + all.size());
        check(new TreeSet<>(all.stream().map(l -> l.mountKey() + "#" + l.probeId()).toList()).size() == 8,
            "each landing is reported exactly once");
        check(tracker.poll(manager, store).isEmpty(), "polling again reports nothing new");
        check(all.stream().allMatch(l -> Math.abs(l.position().y()) < 1.0e-6), "landing position is the impact point");

        store.add(observation("A", 1, 1, 10));
        store.add(observation("B", 1, 1, 10));
        // Cannon A launches a second salvo (cooldown is 0); B does not.
        check(manager.launchSalvo(a, 4, 301) == ProbeSalvoManager.LaunchResult.LAUNCHED, "second salvo on A");
        tracker.poll(manager, store);
        check(store.observations("A").size() == 1, "A's earlier observations are kept when its new salvo is seen");
        check(store.observations("B").size() == 1, "B's observations survive");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
