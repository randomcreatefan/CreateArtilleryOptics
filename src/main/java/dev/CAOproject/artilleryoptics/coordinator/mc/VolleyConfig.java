// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import dev.CAOproject.artilleryoptics.config.ModConfig;
import java.util.Locale;

import com.google.gson.JsonObject;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.AbortPolicy;

/**
 * {@code config/artillery_optics/artillery_optics.json, section volley}: {@code abort_policy} is SKIP_FAILED (default: an unavailable cannon is left out, the
 * rest fire) or ABORT_ALL. A file that cannot be understood gives ABORT_ALL for the session, so a typo never fires more than meant.
 */
public final class VolleyConfig {
    private static AbortPolicy policy;

    private VolleyConfig() {}

    public static synchronized AbortPolicy abortPolicy() {
        if (policy == null) policy = load();
        return policy;
    }

    private static AbortPolicy load() {
        try {
            JsonObject json = ModConfig.section("volley");
            if (!json.has("abort_policy")) return AbortPolicy.SKIP_FAILED;
            return AbortPolicy.valueOf(json.get("abort_policy").getAsString().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read the volley settings; using ABORT_ALL this session", e);
            return AbortPolicy.ABORT_ALL;
        }
    }
}
