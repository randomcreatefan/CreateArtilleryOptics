// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration.cbc;

import dev.CAOproject.artilleryoptics.config.ModConfig;

import com.google.gson.JsonObject;
import dev.CAOproject.artilleryoptics.ArtilleryOptics;

/**
 * {@code config/artillery_optics/artillery_optics.json, section reference}: the load probes and the solver assume, independent of what is in the cannon.
 * {@code shell}: entity id of the reference shell (its drag and gravity come from CBC's own data for it). {@code charges}: powder charges in the
 * reference load (default 4, one big cartridge). {@code power_per_charge}: launch speed one charge adds, blocks per tick (a starting assumption:
 * check it with /artilleryoptics reference against a loaded cannon). {@code speed_override}: launch speed in blocks per tick that
 * replaces the computed one when above zero. A bad file is reported and the defaults are used for that session.
 */
public final class ReferenceConfig {
    public record Values(String shell, int charges, double powerPerCharge, double speedOverride) {}

    private static final Values DEFAULTS = new Values("createbigcannons:he_shell", dev.CAOproject.artilleryoptics.reference.ReferenceLoad.BIG_CARTRIDGE_CHARGES, 2.0, 0.0);
    private static Values values;

    private ReferenceConfig() {}

    public static synchronized Values get() {
        if (values == null) values = load();
        return values;
    }

    public static synchronized void reload() { values = load(); }

    private static Values load() {
        try {
            JsonObject o = ModConfig.section("reference");
            return new Values(o.has("shell") ? o.get("shell").getAsString() : DEFAULTS.shell(),
                o.has("charges") ? Math.max(0, o.get("charges").getAsInt()) : DEFAULTS.charges(),
                o.has("power_per_charge") ? o.get("power_per_charge").getAsDouble() : DEFAULTS.powerPerCharge(),
                o.has("speed_override") ? Math.max(0.0, o.get("speed_override").getAsDouble()) : DEFAULTS.speedOverride());
        } catch (RuntimeException e) {
            ArtilleryOptics.LOGGER.error("Could not read the reference load; using the default this session", e);
            return DEFAULTS;
        }
    }
}
