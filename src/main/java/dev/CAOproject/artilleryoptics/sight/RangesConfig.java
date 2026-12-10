// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import dev.CAOproject.artilleryoptics.config.ModConfig;

import com.google.gson.JsonObject;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;

/**
 * {@code config/artillery_optics/artillery_optics.json, section ranges}: two separately configurable distances, both defaulting to Create's
 * Redstone Link range (Create's {@code logistics.linkRange}, default 256, a spherical distance check):
 * <ul>
 * <li>{@code link_range}: how far a Designator can be from its linked cannon mount and still work; also the radius the
 * debug commands use to find a mount;</li>
 * <li>{@code artillery_link_range}: reserved for the artillery link mechanic (cannon identity and Coordinator
 * interaction). Nothing reads it yet.</li>
 * </ul>
 * The values are copies of Create's default, not read from Create at runtime, so changing Create's config does not move
 * them. A bad file is reported and the defaults are used for that session.
 */
public final class RangesConfig {
    public static final double DEFAULT_RANGE = 256.0;
    private static boolean loaded;
    private static double linkRange = DEFAULT_RANGE;
    private static double artilleryLinkRange = DEFAULT_RANGE;

    private RangesConfig() {}

    public static synchronized double linkRange() {
        ensureLoaded();
        return linkRange;
    }

    public static synchronized double artilleryLinkRange() {
        ensureLoaded();
        return artilleryLinkRange;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            JsonObject root = ModConfig.section("ranges");
            if (root.has("link_range")) linkRange = positive(root.get("link_range").getAsDouble());
            if (root.has("artillery_link_range")) artilleryLinkRange = positive(root.get("artillery_link_range").getAsDouble());
        } catch (RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read the ranges; using {} blocks this session", DEFAULT_RANGE, e);
        }
    }

    private static double positive(double value) {
        return value > 0.0 ? value : DEFAULT_RANGE;
    }
}
