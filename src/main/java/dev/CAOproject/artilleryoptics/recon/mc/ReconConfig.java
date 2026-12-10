// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import dev.CAOproject.artilleryoptics.config.ModConfig;

import com.google.gson.JsonObject;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;

/**
 * M3 on/off switch, {@code config/artillery_optics/artillery_optics.json, section recon}. The file is created with {@code "enabled": false} so a
 * first build behaves exactly like M1; turn it on to try landing-sphere reconnaissance. {@code /artilleryoptics recon on|off}
 * flips it for the running session without touching the file.
 */
public final class ReconConfig {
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
        try {
            JsonObject root = ModConfig.section("recon");
            enabled = root.has("enabled") && root.get("enabled").getAsBoolean();
        } catch (RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read the recon settings; reconnaissance stays disabled", e);
        }
    }
}
