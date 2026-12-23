// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.List;

public final class SiteSurveySelfTest {
    private SiteSurveySelfTest() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        testRadius();
        testChunks();
        testGrid();
        testSweep();
        System.out.println("Site survey: all self-tests passed.");
    }

    private static void testRadius() {
        check(SiteSurvey.radiusFor(true, 112.1, 160.0) == 112.1, "the radius is the envelope start");
        check(SiteSurvey.radiusFor(true, 20.0, 160.0) == SiteSurvey.MIN_RADIUS, "never below 32");
        check(SiteSurvey.radiusFor(true, 500.0, 160.0) == 160.0, "never above the cap");
        check(SiteSurvey.radiusFor(true, 500.0, 999.0) == SiteSurvey.HARD_MAX_RADIUS, "the cap itself is at most 160");
        check(SiteSurvey.radiusFor(true, 112.0, 50.0) == 50.0, "a smaller configured cap wins");
        check(SiteSurvey.radiusFor(false, 0.0, 160.0) == SiteSurvey.DEFAULT_RADIUS, "no envelope: the default radius");
        check(SiteSurvey.radiusFor(true, Double.NaN, 160.0) == SiteSurvey.DEFAULT_RADIUS, "a NaN envelope start is not trusted");
    }

    private static void testChunks() {
        List<int[]> small = SiteSurvey.chunksFor(8.0, 8.0, 10.0);
        check(small.size() == 5, "a 10 block disc in the middle of a chunk touches it and its four neighbours: " + small.size());
        check(small.get(0)[0] == 0 && small.get(0)[1] == 0, "the home chunk comes first");
        List<int[]> big = SiteSurvey.chunksFor(0.5, 0.5, 112.0);
        double last = -1;
        for (int[] c : big) {
            double dx = c[0] * 16.0 + 8.0 - 0.5;
            double dz = c[1] * 16.0 + 8.0 - 0.5;
            double d = dx * dx + dz * dz;
            check(d >= last, "chunks are ordered nearest first");
            last = d;
        }
        java.util.Set<Long> listed = new java.util.HashSet<>();
        for (int[] c : big) listed.add(((long) c[0] << 32) | (c[1] & 0xFFFFFFFFL));
        for (int x = -120; x <= 120; x++) {
            for (int z = -120; z <= 120; z++) {
                double dx = x + 0.5 - 0.5;
                double dz = z + 0.5 - 0.5;
                if (dx * dx + dz * dz > 112.0 * 112.0) continue;
                long key = ((long) Math.floorDiv(x, 16) << 32) | (Math.floorDiv(z, 16) & 0xFFFFFFFFL);
                check(listed.contains(key), "every column inside the disc is in a listed chunk: " + x + "," + z);
            }
        }
        check(big.size() < 200, "a 112 block disc is well under 200 chunks: " + big.size());
    }

    private static void testGrid() {
        ColumnGrid g = SiteSurvey.grid(0, 0, 8.0, 8.0, 6.0, (x, z) -> 70 + x);
        check(g.originX() == 0 && g.originZ() == 0 && g.sizeX() == 16 && g.sizeZ() == 16, "a 16 x 16 grid at the chunk origin");
        check(g.at(8, 8) == 78, "a column inside the disc is read (70 + x)");
        check(g.at(0, 0) == ColumnGrid.UNKNOWN, "a column outside the disc is UNKNOWN");
        check(g.at(15, 15) == ColumnGrid.UNKNOWN, "including the far corner");
        int known = SiteSurvey.knownColumns(g);
        check(known > 80 && known < 130, "about pi * 36 columns are read: " + known);
        ColumnGrid unreadable = SiteSurvey.grid(0, 0, 8.0, 8.0, 6.0, (x, z) -> ColumnGrid.UNKNOWN);
        check(SiteSurvey.knownColumns(unreadable) == 0, "an unreadable chunk carries nothing");
        ColumnGrid negative = SiteSurvey.grid(-1, -1, -8.0, -8.0, 6.0, (x, z) -> 64);
        check(negative.originX() == -16 && negative.at(-8, -8) == 64, "negative chunk coordinates line up");
    }

    private static void testSweep() {
        SiteSurvey.Sweep s = SiteSurvey.sweep(8.0, 8.0, 10.0);
        check(s.size() == 5 && !s.done(), "a fresh sweep has its chunks to do");
        int n = 0;
        while (s.poll() != null) n++;
        check(n == 5 && s.done() && s.poll() == null, "it hands out each chunk once and then is done");
    }
}
