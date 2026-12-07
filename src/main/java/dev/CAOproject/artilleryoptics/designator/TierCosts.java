// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Material cost of upgrading a Designator. Each tier has a step cost (the price of reaching it from the tier
 * below); buying a target tier directly pays the step costs of every intervening tier.
 *
 * The default prices follow the approved cost table ({@link #defaults()}); a config file can override them.
 */
public final class TierCosts {
    /** Item id (for example "minecraft:diamond") to count. Immutable. */
    public record Cost(Map<String, Integer> items) {
        public static final Cost FREE = new Cost(Map.of());

        public Cost {
            items = Map.copyOf(items);
        }

        public Cost plus(Cost other) {
            Map<String, Integer> merged = new LinkedHashMap<>(items);
            other.items.forEach((id, count) -> merged.merge(id, count, Integer::sum));
            return new Cost(merged);
        }

        /** True when the given inventory totals cover every item of this cost. */
        public boolean isAffordable(Map<String, Integer> inventory) {
            return items.entrySet().stream().allMatch(e -> inventory.getOrDefault(e.getKey(), 0) >= e.getValue());
        }
    }

    private final EnumMap<DesignatorTier, Cost> stepCosts = new EnumMap<>(DesignatorTier.class);

    public TierCosts(Map<DesignatorTier, Cost> steps) {
        for (DesignatorTier tier : DesignatorTier.values()) stepCosts.put(tier, steps.getOrDefault(tier, Cost.FREE));
        stepCosts.put(DesignatorTier.MK_I, Cost.FREE); // the base tier is never bought
        stepCosts.put(DesignatorTier.MK_VI, Cost.FREE); // crafted, not bought
    }

    /** Items of the approved upgrade cost table, in table order. */
    private static final String[] TABLE_ITEMS = {
        "create:precision_mechanism", "create:brass_sheet", "create:electron_tube", "create:polished_rose_quartz",
        "create:sturdy_sheet", "artillery_optics:optical_assembly", "artillery_optics:surveying_mechanism",
        "artillery_optics:control_assembly"};

    /** Cumulative totals from the approved table: one row per item, columns Mk II, Mk III, Mk IV, Mk V. */
    private static final int[][] TABLE_TOTALS = {
        {2, 6, 12, 20},
        {8, 16, 28, 44},
        {2, 6, 12, 20},
        {2, 4, 8, 12},
        {0, 2, 6, 12},
        {0, 1, 2, 3},
        {0, 0, 1, 2},
        {0, 0, 0, 1}};

    private static final DesignatorTier[] TABLE_TIERS = {
        DesignatorTier.MK_II, DesignatorTier.MK_III, DesignatorTier.MK_IV, DesignatorTier.MK_V};

    /**
     * The approved cost table (recorded 2026-11-22). The table lists cumulative totals for each target tier; the step cost
     * of a tier is the difference from the tier below, so buying a tier directly, or one step at a time, pays the same
     * total and no tier is ever charged twice. Zero entries are omitted.
     */
    public static TierCosts defaults() {
        Map<DesignatorTier, Cost> steps = new EnumMap<>(DesignatorTier.class);
        for (int column = 0; column < TABLE_TIERS.length; column++) {
            Map<String, Integer> step = new LinkedHashMap<>();
            for (int row = 0; row < TABLE_ITEMS.length; row++) {
                int previous = column == 0 ? 0 : TABLE_TOTALS[row][column - 1];
                int difference = TABLE_TOTALS[row][column] - previous;
                if (difference > 0) step.put(TABLE_ITEMS[row], difference);
            }
            steps.put(TABLE_TIERS[column], new Cost(step));
        }
        return new TierCosts(steps);
    }

    public Cost stepCost(DesignatorTier tier) { return stepCosts.get(tier); }

    /** Cost of going from one tier to a higher one: the sum of every step in between. Free when target is not higher. */
    public Cost cumulative(DesignatorTier from, DesignatorTier to) {
        Cost total = Cost.FREE;
        for (DesignatorTier tier : DesignatorTier.values()) {
            if (tier.isUpgradable() && tier.isHigherThan(from) && !tier.isHigherThan(to)) total = total.plus(stepCosts.get(tier));
        }
        return total;
    }

    public boolean canAfford(DesignatorTier from, DesignatorTier to, Map<String, Integer> inventory) {
        return to.isUpgradable() && to.isHigherThan(from) && cumulative(from, to).isAffordable(inventory);
    }
}
