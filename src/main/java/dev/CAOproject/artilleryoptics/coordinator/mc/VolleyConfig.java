// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import com.google.gson.JsonParser;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.volley.VolleyPlanner.AbortPolicy;
import net.fabricmc.loader.api.FabricLoader;

/**
 * {@code config/artillery_optics/volley.json}: {@code abort_policy} is SKIP_FAILED (default: an unavailable cannon is left out, the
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
        Path file = FabricLoader.getInstance().getConfigDir().resolve("artillery_optics").resolve("volley.json");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "{\n  \"abort_policy\": \"SKIP_FAILED\"\n}\n");
                return AbortPolicy.SKIP_FAILED;
            }
            var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (!json.has("abort_policy")) return AbortPolicy.SKIP_FAILED;
            return AbortPolicy.valueOf(json.get("abort_policy").getAsString().toUpperCase(Locale.ROOT));
        } catch (IOException | RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read {}; using ABORT_ALL this session", file, e);
            return AbortPolicy.ABORT_ALL;
        }
    }
}
