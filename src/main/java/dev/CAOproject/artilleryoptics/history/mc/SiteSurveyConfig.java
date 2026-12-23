// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history.mc;

import com.google.gson.JsonObject;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.config.ModConfig;
import dev.CAOproject.artilleryoptics.recon.SiteSurvey;

/**
 * config/artillery_optics/survey.json: {@code enabled} (default true), {@code max_radius} (default 160, 16 to 160),
 * {@code chunks_per_tick} per cannon (default 1, 1 to 4), {@code pause_seconds} between passes (default 10, 1 to 300).
 * A file that cannot be read turns the survey off for the session rather than guessing.
 */
public final class SiteSurveyConfig {
    public record Values(boolean enabled, double maxRadius, int chunksPerTick, int pauseTicks) {}

    private static Values cached;

    private SiteSurveyConfig() {}

    public static synchronized Values get() {
        if (cached == null) {
            try {
                JsonObject json = ModConfig.section("survey");
                boolean enabled = !json.has("enabled") || json.get("enabled").getAsBoolean();
                double radius = json.has("max_radius") ? json.get("max_radius").getAsDouble() : SiteSurvey.HARD_MAX_RADIUS;
                int chunks = json.has("chunks_per_tick") ? json.get("chunks_per_tick").getAsInt() : 1;
                double pause = json.has("pause_seconds") ? json.get("pause_seconds").getAsDouble() : 10.0;
                cached = new Values(enabled, Math.max(16.0, Math.min(radius, SiteSurvey.HARD_MAX_RADIUS)), Math.max(1, Math.min(chunks, 4)),
                    (int) Math.round(Math.max(1.0, Math.min(pause, 300.0)) * 20.0));
            } catch (RuntimeException e) {
                ArtilleryOptics.LOGGER.error("Could not read survey.json; the site survey is off this session", e);
                cached = new Values(false, SiteSurvey.DEFAULT_RADIUS, 1, 200);
            }
        }
        return cached;
    }
}
