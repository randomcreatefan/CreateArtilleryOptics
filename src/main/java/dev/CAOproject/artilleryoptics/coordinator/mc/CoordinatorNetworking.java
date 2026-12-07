// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import net.minecraft.util.Identifier;

public final class CoordinatorNetworking {
    /** Client to server: open or refresh the map of the held Coordinator. No payload. The server resolves, checks access and answers with {@link #MAP_DATA}. */
    public static final Identifier OPEN_MAP = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_open_map");
    /** Server to client: {@link MapData} of the Coordinator, for the dimension the player is in. Opens the map screen, or refreshes it when open. */
    public static final Identifier MAP_DATA = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_map_data");

    /** Client to server: a map right-click, as two ints (block X, block Z). The server answers in chat and turns nothing. */
    public static final Identifier TARGET_PICK = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_target_pick");

    private CoordinatorNetworking() {}
}
