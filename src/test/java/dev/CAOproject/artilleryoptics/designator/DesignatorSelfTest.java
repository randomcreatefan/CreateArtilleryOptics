// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator;

import java.util.Map;

public final class DesignatorSelfTest {
    private DesignatorSelfTest() {}

    public static void main(String[] args) {
        testTiers();
        testCosts();
        testRechargeFromEmpty();
        testNoAccrualWhenFull();
        testCapacitySwitching();
        testPartialProgressCarriesOver();
        testConsume();
        testExactProgressRoundTrip();
        testScrollModel();
        System.out.println("Designator core: all self-tests passed.");
    }

    private static void testTiers() {
        int[] capacity = {5, 10, 15, 20, 25, 30};
        double[] seconds = {6.0, 3.0, 2.0, 1.5, 1.2, 1.0};
        for (DesignatorTier tier : DesignatorTier.values()) {
            check(tier.capacity() == capacity[tier.ordinal()], tier + " capacity");
            check(Math.abs(tier.rechargeSecondsPerProbe() - seconds[tier.ordinal()]) < 1.0e-9, tier + " recharge");
        }
        check(DesignatorTier.MK_I.higherTiers().size() == 4, "Mk I sees four higher tiers");
        check(DesignatorTier.MK_V.higherTiers().isEmpty() && DesignatorTier.MK_V.next() == null,
            "Mk V is the top of the upgrade menu");
        check(!DesignatorTier.MK_VI.isUpgradable(), "Heaven's Fury is crafted, not bought");
        for (DesignatorTier tier : DesignatorTier.values()) {
            check(tier.capacity() == tier.probesPerBand() * DesignatorTier.BAND_COUNT, tier + " is a whole number of probes per band");
            check(tier.probesPerBand() == tier.ordinal() + 1, tier + " adds one probe per band per tier");
        }
    }

    private static void testCosts() {
        TierCosts costs = TierCosts.defaults();
        TierCosts.Cost sum = TierCosts.Cost.FREE;
        for (DesignatorTier tier : new DesignatorTier[] {DesignatorTier.MK_II, DesignatorTier.MK_III, DesignatorTier.MK_IV, DesignatorTier.MK_V}) {
            sum = sum.plus(costs.stepCost(tier));
        }
        check(costs.cumulative(DesignatorTier.MK_I, DesignatorTier.MK_V).equals(sum), "Mk I -> Mk V pays II+III+IV+V");
        TierCosts.Cost threeToFour = costs.cumulative(DesignatorTier.MK_II, DesignatorTier.MK_IV);
        check(threeToFour.equals(costs.stepCost(DesignatorTier.MK_III).plus(costs.stepCost(DesignatorTier.MK_IV))),
            "Mk II -> Mk IV pays III+IV only");
        check(costs.cumulative(DesignatorTier.MK_III, DesignatorTier.MK_III).items().isEmpty(), "same tier is free");
        check(costs.cumulative(DesignatorTier.MK_IV, DesignatorTier.MK_II).items().isEmpty(), "downgrades cost nothing");
        check(!costs.canAfford(DesignatorTier.MK_IV, DesignatorTier.MK_II, Map.of()), "cannot 'buy' a lower tier");
        check(!costs.canAfford(DesignatorTier.MK_I, DesignatorTier.MK_II, Map.of("create:brass_sheet", 8)), "missing items");
        Map<String, Integer> mkII = Map.of("create:precision_mechanism", 2, "create:brass_sheet", 8, "create:electron_tube", 2,
            "create:polished_rose_quartz", 2);
        check(costs.canAfford(DesignatorTier.MK_I, DesignatorTier.MK_II, mkII), "exact payment is affordable");
        check(!costs.canAfford(DesignatorTier.MK_I, DesignatorTier.MK_II, Map.of("create:precision_mechanism", 2, "create:brass_sheet", 8,
            "create:electron_tube", 2, "create:polished_rose_quartz", 1)), "one item short is not affordable");
        testApprovedTable(costs);
        check(!costs.canAfford(DesignatorTier.MK_V, DesignatorTier.MK_VI, Map.of("minecraft:nether_star", 99)),
            "Mk VI cannot be bought");
        check(costs.cumulative(DesignatorTier.MK_I, DesignatorTier.MK_VI).equals(costs.cumulative(DesignatorTier.MK_I, DesignatorTier.MK_V)),
            "asking for Mk VI never adds a cost");
        // Mk V is the priciest single step.
        int mkV = costs.stepCost(DesignatorTier.MK_V).items().values().stream().mapToInt(Integer::intValue).sum();
        int mkIV = costs.stepCost(DesignatorTier.MK_IV).items().values().stream().mapToInt(Integer::intValue).sum();
        check(mkV > mkIV, "Mk V costs more than Mk IV");
    }

    /** The approved cumulative cost table, written out literally: every column of it must come out exactly. */
    private static void testApprovedTable(TierCosts costs) {
        String[] items = {"create:precision_mechanism", "create:brass_sheet", "create:electron_tube", "create:polished_rose_quartz",
            "create:sturdy_sheet", "artillery_optics:optical_assembly", "artillery_optics:surveying_mechanism",
            "artillery_optics:control_assembly"};
        int[][] table = {
            {2, 6, 12, 20}, {8, 16, 28, 44}, {2, 6, 12, 20}, {2, 4, 8, 12},
            {0, 2, 6, 12}, {0, 1, 2, 3}, {0, 0, 1, 2}, {0, 0, 0, 1}};
        DesignatorTier[] targets = {DesignatorTier.MK_II, DesignatorTier.MK_III, DesignatorTier.MK_IV, DesignatorTier.MK_V};
        for (int column = 0; column < targets.length; column++) {
            java.util.Map<String, Integer> expected = new java.util.HashMap<>();
            for (int row = 0; row < items.length; row++) if (table[row][column] > 0) expected.put(items[row], table[row][column]);
            check(costs.cumulative(DesignatorTier.MK_I, targets[column]).items().equals(expected), "total for " + targets[column] + " matches the table");
        }
        // Upgrading from an existing tier pays only the difference; no tier is charged twice.
        for (int from = 0; from < targets.length; from++) {
            for (int to = from + 1; to < targets.length; to++) {
                java.util.Map<String, Integer> expected = new java.util.HashMap<>();
                for (int row = 0; row < items.length; row++) {
                    int diff = table[row][to] - table[row][from];
                    if (diff > 0) expected.put(items[row], diff);
                }
                check(costs.cumulative(targets[from], targets[to]).items().equals(expected),
                    targets[from] + " to " + targets[to] + " pays only the difference");
            }
        }
        check(costs.cumulative(DesignatorTier.MK_I, DesignatorTier.MK_II).items().keySet().stream().noneMatch(i -> i.contains("sturdy")),
            "Sturdy Sheets are not required for Mk II");
        check(costs.cumulative(DesignatorTier.MK_II, DesignatorTier.MK_III).items().containsKey("create:sturdy_sheet"),
            "Sturdy Sheets are required from Mk III on");
        check(costs.stepCost(DesignatorTier.MK_V).items().values().stream().allMatch(c -> c > 0), "no zero-count entries");
    }

    private static void testRechargeFromEmpty() {
        for (DesignatorTier tier : DesignatorTier.values()) {
            ProbeMagazine magazine = new ProbeMagazine(tier.capacity(), 0, 0L, 0);
            magazine.advanceTo(DesignatorTier.FULL_REFILL_TICKS - 1);
            check(magazine.probes() < tier.capacity(), tier + " not full one tick early");
            magazine.advanceTo(DesignatorTier.FULL_REFILL_TICKS);
            check(magazine.probes() == tier.capacity(), tier + " empty magazine refills in exactly 30 s");
        }
        ProbeMagazine mk1 = new ProbeMagazine(5, 0, 0L, 0);
        mk1.advanceTo(120);
        check(mk1.probes() == 1, "Mk I gains one probe per 6 s");
    }

    private static void testNoAccrualWhenFull() {
        ProbeMagazine magazine = ProbeMagazine.full(8, 0);
        magazine.advanceTo(1000);
        check(magazine.probes() == 8 && magazine.progress() == 0.0, "full magazine banks no progress");
        magazine.tryConsume(1, 1000);
        magazine.advanceTo(1000 + 74);
        check(magazine.probes() == 7, "recharge starts from zero after spending from full");
        magazine.advanceTo(1000 + 75);
        check(magazine.probes() == 8, "Mk II probe returns after 3.75 s");
    }

    private static void testCapacitySwitching() {
        ProbeMagazine magazine = ProbeMagazine.full(20, 0);
        magazine.setCapacity(5, 0);
        check(magazine.probes() == 5, "lower capacity discards excess immediately");
        magazine.setCapacity(20, 0);
        check(magazine.probes() == 5, "switching back does not restore discarded probes");
        magazine.setCapacity(8, 0);
        check(magazine.probes() == 5, "higher capacity grants nothing");

        ProbeMagazine low = new ProbeMagazine(5, 2, 0L, 0);
        low.setCapacity(20, 0);
        check(low.probes() == 2, "raising capacity keeps the current count");
    }

    private static void testPartialProgressCarriesOver() {
        ProbeMagazine magazine = new ProbeMagazine(5, 0, 0L, 0);
        magazine.advanceTo(60); // half of one 120-tick probe
        check(Math.abs(magazine.progress() - 0.5) < 1.0e-9, "half progress");
        magazine.setCapacity(20, 60); // 30-tick probes now
        check(Math.abs(magazine.progress() - 0.5) < 1.0e-9, "progress fraction survives a capacity change");
        magazine.advanceTo(60 + 15);
        check(magazine.probes() == 1, "remaining half completes at the new, faster rate");
    }

    private static void testConsume() {
        ProbeMagazine magazine = ProbeMagazine.full(5, 0);
        check(magazine.tryConsume(5, 0) && magazine.probes() == 0, "spend a whole magazine");
        check(!magazine.tryConsume(1, 0), "empty magazine refuses");
        check(!magazine.tryConsume(2, 100) && magazine.probes() == 0, "a refused spend changes nothing (one probe at 120 ticks)");
        check(magazine.tryConsume(1, 120), "one probe is back at 6 s");
        check(magazine.ticksUntilFull() > 0, "not full yet");
    }

    private static void testExactProgressRoundTrip() {
        ProbeMagazine a = new ProbeMagazine(16, 3, 0L, 0);
        a.advanceTo(1234);
        ProbeMagazine b = new ProbeMagazine(a.capacity(), a.probes(), a.progressUnits(), a.lastTick());
        a.advanceTo(5000);
        b.advanceTo(5000);
        check(a.probes() == b.probes() && a.progressUnits() == b.progressUnits(), "persisted state resumes identically");
        // Many small steps equal one big step (no floating-point drift).
        ProbeMagazine stepped = new ProbeMagazine(16, 0, 0L, 0);
        for (long t = 1; t <= 600; t++) stepped.advanceTo(t);
        check(stepped.probes() == 16, "600 single-tick steps refill exactly");
    }

    private static void testScrollModel() {
        ScrollModel scroll = new ScrollModel();
        scroll.setSizes(200, 300);
        check(!scroll.scrollable() && scroll.maxOffset() == 0, "content that fits does not scroll");
        check(!scroll.scrollBy(50) && scroll.offset() == 0, "scrolling a short list changes nothing");

        scroll.setSizes(432, 150);
        check(scroll.scrollable() && scroll.maxOffset() == 282, "taller content scrolls by the overflow");
        check(scroll.scrollBy(40) && scroll.offset() == 40, "scroll down");
        check(!scroll.scrollBy(-100) == false && scroll.offset() == 0, "cannot scroll above the top");
        scroll.scrollBy(1000);
        check(scroll.offset() == 282, "cannot scroll past the bottom");
        check(!scroll.scrollBy(10), "no change at the bottom");

        // Rows of 72 px: at offset 282 the first rows are gone and the last is visible.
        check(!scroll.isVisible(0, 72), "first row scrolled out");
        check(scroll.isVisible(360, 72), "last row visible at the bottom");
        scroll.scrollBy(-1000);
        check(scroll.isVisible(0, 72) && !scroll.isVisible(432, 72), "top of the list shows the first rows only");
        check(scroll.rowY(144) == 144, "no offset at the top");

        scroll.scrollBy(100);
        scroll.setSizes(200, 150); // the list shrank (for example after buying a tier)
        check(scroll.offset() <= scroll.maxOffset() && scroll.offset() == 50, "offset is re-clamped when the content shrinks");
        scroll.setSizes(100, 150);
        check(scroll.offset() == 0, "and returns to the top when everything fits");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
    }
}
