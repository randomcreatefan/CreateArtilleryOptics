// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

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
 * {@code config/artillery_optics/rotation.json}: whether the Coordinator may turn cannons. {@code mode}: OFF (never) or RATE_LIMITED
 * (turns the mount at the given speeds, within its own elevation limits). {@code require_kinetic_power}: when true the mount must be
 * turning under Create power (nonzero speed) for the order to progress. This replaces the earlier rule that the Coordinator could
 * not aim cannons; it is switchable here. A bad file is reported and the defaults are used for that session.
 */
public final class RotationConfig {
    public record Values(String mode, double yawDegreesPerSecond, double pitchDegreesPerSecond, boolean requireKineticPower) {
        public boolean enabled() { return mode.equals("RATE_LIMITED"); }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Values DEFAULTS = new Values("RATE_LIMITED", 10.0, 10.0, false);
    private static Values values;

    private RotationConfig() {}

    public static synchronized Values get() {
        if (values == null) values = load();
        return values;
    }

    private static Values load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("artillery_optics").resolve("rotation.json");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                JsonObject o = new JsonObject();
                o.addProperty("mode", DEFAULTS.mode());
                o.addProperty("yaw_degrees_per_second", DEFAULTS.yawDegreesPerSecond());
                o.addProperty("pitch_degrees_per_second", DEFAULTS.pitchDegreesPerSecond());
                o.addProperty("require_kinetic_power", DEFAULTS.requireKineticPower());
                try (Writer writer = Files.newBufferedWriter(file)) { GSON.toJson(o, writer); }
                return DEFAULTS;
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                String mode = o.has("mode") ? o.get("mode").getAsString().toUpperCase(java.util.Locale.ROOT) : DEFAULTS.mode();
                if (!mode.equals("OFF") && !mode.equals("RATE_LIMITED")) mode = "OFF";
                return new Values(mode,
                    o.has("yaw_degrees_per_second") ? Math.max(0.1, o.get("yaw_degrees_per_second").getAsDouble()) : DEFAULTS.yawDegreesPerSecond(),
                    o.has("pitch_degrees_per_second") ? Math.max(0.1, o.get("pitch_degrees_per_second").getAsDouble()) : DEFAULTS.pitchDegreesPerSecond(),
                    o.has("require_kinetic_power") && o.get("require_kinetic_power").getAsBoolean());
            }
        } catch (IOException | JsonParseException | IllegalStateException | NumberFormatException e) {
            ArtilleryOptics.LOGGER.error("Could not read {}; using the default rotation settings this session", file, e);
            return DEFAULTS;
        }
    }
}
