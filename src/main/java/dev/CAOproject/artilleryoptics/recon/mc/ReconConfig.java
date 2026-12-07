// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import net.fabricmc.loader.api.FabricLoader;

/**
 * M3 on/off switch, {@code config/artillery_optics/recon.json}. The file is created with {@code "enabled": false} so a
 * first build behaves exactly like M1; turn it on to try landing-sphere reconnaissance. {@code /artilleryoptics recon on|off}
 * flips it for the running session without touching the file.
 */
public final class ReconConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static boolean loaded;
    private static boolean enabled;

    private ReconConfig() {}

    public static synchronized boolean enabled() {
        if (!loaded) reload();
        return enabled;
    }

    public static synchronized void setEnabled(boolean value) {
        loaded = true;
        enabled = value;
    }

    public static synchronized void reload() {
        loaded = true;
        enabled = false;
        Path file = FabricLoader.getInstance().getConfigDir().resolve("artillery_optics").resolve("recon.json");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                JsonObject defaults = new JsonObject();
                defaults.addProperty("enabled", false);
                try (Writer writer = Files.newBufferedWriter(file)) {
                    GSON.toJson(defaults, writer);
                }
                return;
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                enabled = root.has("enabled") && root.get("enabled").getAsBoolean();
            }
        } catch (IOException | JsonParseException | IllegalStateException e) {
            ArtilleryOptics.LOGGER.error("Could not read {}; reconnaissance stays disabled", file, e);
        }
    }
}
