// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics;

import dev.CAOproject.artilleryoptics.client.CoordinatorClient; // M7-HOOK
import dev.CAOproject.artilleryoptics.client.SightClient;
import dev.CAOproject.artilleryoptics.recon.mc.ReconClient; // M3-HOOK
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public final class ArtilleryOpticsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SightClient.init();
        ReconClient.init(); // M3-HOOK
        CoordinatorClient.init(); // M7-HOOK
        HudRenderCallback.EVENT.register((drawContext, tickDelta) -> ArtilleryOpticsHud.render(drawContext));
    }
}
