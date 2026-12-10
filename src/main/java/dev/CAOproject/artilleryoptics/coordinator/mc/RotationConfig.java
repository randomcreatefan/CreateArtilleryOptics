// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import dev.CAOproject.artilleryoptics.config.ModConfig;

import com.google.gson.JsonObject;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;

/**
 * {@code config/artillery_optics/artillery_optics.json, section rotation}: whether the Coordinator may turn cannons. {@code mode}: OFF (never) or RATE_LIMITED
 * (turns the mount at the given speeds, within its own elevation limits). {@code require_kinetic_power}: when true the mount must be
 * turning under Create power (nonzero speed) for the order to progress. This replaces the earlier rule that the Coordinator could
 * not aim cannons; it is switchable here. A bad file is reported and the defaults are used for that session.
 */
public final class RotationConfig {
    public record Values(String mode, double yawDegreesPerSecond, double pitchDegreesPerSecond, boolean requireKineticPower) {
        public boolean enabled() { return mode.equals("RATE_LIMITED"); }
    }

    private static final Values DEFAULTS = new Values("RATE_LIMITED", 10.0, 10.0, false);
    private static Values values;

    private RotationConfig() {}

    public static synchronized Values get() {
        if (values == null) values = load();
        return values;
    }

    private static Values load() {
        try {
            JsonObject o = ModConfig.section("rotation");
            String mode = o.has("mode") ? o.get("mode").getAsString().toUpperCase(java.util.Locale.ROOT) : DEFAULTS.mode();
            if (!mode.equals("OFF") && !mode.equals("RATE_LIMITED")) mode = "OFF";
            return new Values(mode,
                o.has("yaw_degrees_per_second") ? Math.max(0.1, o.get("yaw_degrees_per_second").getAsDouble()) : DEFAULTS.yawDegreesPerSecond(),
                o.has("pitch_degrees_per_second") ? Math.max(0.1, o.get("pitch_degrees_per_second").getAsDouble()) : DEFAULTS.pitchDegreesPerSecond(),
                o.has("require_kinetic_power") && o.get("require_kinetic_power").getAsBoolean());
        } catch (RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read the rotation settings; using the defaults this session", e);
            return DEFAULTS;
        }
    }
}
