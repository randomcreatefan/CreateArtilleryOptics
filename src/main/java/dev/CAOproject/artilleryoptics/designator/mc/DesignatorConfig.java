// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator.mc;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.ProbeMagazine;
import dev.CAOproject.artilleryoptics.designator.TierCosts;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings that live in {@code config/artillery_optics/}. For now: the tier upgrade costs
 * ({@code tier_costs.json}). The file is written with PLACEHOLDER costs the first time and never overwritten; a file
 * that fails to parse is reported and the placeholder defaults are used for that run.
 */
public final class DesignatorConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static TierCosts costs;

    private DesignatorConfig() {}

    public static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve("artillery_optics");
    }

    public static synchronized TierCosts costs() {
        if (costs == null) costs = load();
        return costs;
    }

    public static synchronized void reload() {
        costs = load();
    }

    private static TierCosts load() {
        TierCosts defaults = TierCosts.defaults();
        Path file = directory().resolve("tier_costs.json");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                try (Writer writer = Files.newBufferedWriter(file)) {
                    GSON.toJson(toJson(defaults), writer);
                }
                ArtilleryOptics.LOGGER.info("Wrote default tier costs to {}", file);
                return defaults;
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                return parse(JsonParser.parseReader(reader).getAsJsonObject());
            }
        } catch (IOException | JsonParseException | IllegalStateException e) {
            ArtilleryOptics.LOGGER.error("Could not read {}; using the default costs for this session", file, e);
            return defaults;
        }
    }

    private static JsonObject toJson(TierCosts source) {
        JsonObject root = new JsonObject();
        root.addProperty("_note", "Defaults follow the approved cost table. Each tier lists the price of reaching it from the tier below; "
            + "buying a higher tier directly pays every step in between. Keys are item ids. Delete this file to regenerate the defaults.");
        for (DesignatorTier tier : DesignatorTier.values()) {
            if (tier == DesignatorTier.MK_I || !tier.isUpgradable()) continue;
            JsonObject items = new JsonObject();
            source.stepCost(tier).items().forEach(items::addProperty);
            root.add(key(tier), items);
        }
        return root;
    }

    private static TierCosts parse(JsonObject root) {
        Map<DesignatorTier, TierCosts.Cost> steps = new LinkedHashMap<>();
        for (DesignatorTier tier : DesignatorTier.values()) {
            if (tier == DesignatorTier.MK_I || !tier.isUpgradable() || !root.has(key(tier))) continue;
            Map<String, Integer> items = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject(key(tier)).entrySet()) {
                int count = entry.getValue().getAsInt();
                if (count < 1) {
                    ArtilleryOptics.LOGGER.warn("tier_costs.json: ignoring {} for {} (count must be positive)",
                        entry.getKey(), key(tier));
                    continue;
                }
                items.put(entry.getKey(), count);
            }
            steps.put(tier, new TierCosts.Cost(items));
        }
        return new TierCosts(steps);
    }

    private static String key(DesignatorTier tier) {
        return tier.name().toLowerCase(java.util.Locale.ROOT);
    }
}
