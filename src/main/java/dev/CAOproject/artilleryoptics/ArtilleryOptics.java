// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics;

import dev.CAOproject.artilleryoptics.command.ArtilleryOpticsCommand;
import dev.CAOproject.artilleryoptics.coordinator.mc.CoordinatorService; // M6-HOOK
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService; // M5-HOOK
import dev.CAOproject.artilleryoptics.integration.ProbeRuntime;
import dev.CAOproject.artilleryoptics.integration.cbc.PhysicsValidator;
import dev.CAOproject.artilleryoptics.item.ArtilleryOpticsItems;
import dev.CAOproject.artilleryoptics.item.ArtilleryOpticsRecipes;
import dev.CAOproject.artilleryoptics.recon.mc.ReconService; // M3-HOOK
import dev.CAOproject.artilleryoptics.sight.SightService;
import dev.CAOproject.artilleryoptics.sight.UpgradeService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ArtilleryOptics implements ModInitializer {
    public static final String MOD_ID = "artillery_optics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(container ->
            LOGGER.info("Artillery Optics {} starting (artifact: {})", container.getMetadata().getVersion().getFriendlyString(),
                container.getOrigin().getPaths()));
        ArtilleryOpticsItems.register();
        ArtilleryOpticsRecipes.register();
        ProbeRuntime.register();
        PhysicsValidator.register();
        SightService.register();
        UpgradeService.register();
        ReconService.register(); // M3-HOOK
        CannonIdentityService.register(); // M5-HOOK
        CoordinatorService.register(); // M6-HOOK
        CommandRegistrationCallback.EVENT.register(
            (dispatcher, registryAccess, environment) -> ArtilleryOpticsCommand.register(dispatcher));
    }
}
