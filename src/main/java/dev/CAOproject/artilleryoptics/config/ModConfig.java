// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.CAOproject.artilleryoptics.designator.mc.DesignatorConfig;
import net.fabricmc.loader.api.FabricLoader;

/** {@code config/artillery_optics/artillery_optics.json}. Each feature reads its own section and validates it itself. */
public final class ModConfig {
    private static final String DEFAULTS = """
        {
          "ranges": {"link_range": 256.0, "artillery_link_range": 256.0},
          "recon": {"enabled": true},
          "reference": {"shell": "createbigcannons:he_shell", "charges": 4, "power_per_charge": 2.0, "speed_override": 0.0},
          "rotation": {"mode": "RATE_LIMITED", "yaw_degrees_per_second": 10.0, "pitch_degrees_per_second": 10.0, "require_kinetic_power": false},
          "volley": {"abort_policy": "SKIP_FAILED"},
          "survey": {"enabled": true, "max_radius": 160.0, "chunks_per_tick": 1, "pause_seconds": 10.0}
        }
        """;

/* note from gabe (12/12/2026):
 * recon is never meant to be off UNLESS some poor disgraced is trying to study the mod history
 * and even then it's probs not worth to disable a crucial part of infra...
 * just sayin (idk, feats rely on M3 so i think it should be on)
 */

    private ModConfig() {}

    /** Throws a RuntimeException when the file, or the old file this section would come from, cannot be read. */
    public static synchronized JsonObject section(String name) {
        JsonObject defaults = JsonParser.parseString(DEFAULTS).getAsJsonObject();
        defaults.add("tier_costs", DesignatorConfig.defaultJson());
        ConfigStore.Loaded loaded = ConfigStore.load(FabricLoader.getInstance().getConfigDir().resolve("artillery_optics"), defaults);
        if (loaded.broken().contains(name)) throw new IllegalStateException(name + ".json could not be parsed");
        return loaded.root().getAsJsonObject(name);
    }
}
