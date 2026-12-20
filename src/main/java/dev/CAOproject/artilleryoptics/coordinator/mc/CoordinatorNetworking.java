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

    /**
     * Client to server: the map's FIRE button. A byte mode ({@link #FIRE_NOW} or {@link #FIRE_AT_PICK}), the selected cannon as
     * four ints (x, y, z) and a varint generation, for {@link #FIRE_AT_PICK} the picked column as two ints (x, z), and a boolean
     * saying the operator has accepted an arc through light cover (only acted on for {@link #FIRE_AT_PICK}). The server
     * re-checks everything (held Coordinator, access, registration, identity, loaded) and answers with {@link #FIRE_RESULT}.
     */
    public static final Identifier FIRE_REQUEST = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_fire_request");
    /** Server to client: one line of text saying what the fire request did or why it did not. */
    public static final Identifier FIRE_RESULT = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_fire_result");

    /**
     * Server to client: {@link RadarIntel} for the held, linked Designator's radar: history cells and Spotter markers of the Coordinators
     * its cannon is registered on (and the player may use). Sent when something changed; an empty one clears the readback.
     */
    public static final Identifier RADAR_INTEL = new Identifier(ArtilleryOptics.MOD_ID, "radar_intel");

    /** Client to server: ask for the rotation orders running on this Coordinator's cannons in the player's dimension. No payload. Answered with {@link #ORDER_STATUS}. */
    public static final Identifier ORDER_STATUS_REQUEST = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_order_status_request");
    /** Server to client: a list of {@link OrderStatus}, one per cannon that has an order (empty when none). */
    public static final Identifier ORDER_STATUS = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_order_status");

    /**
     * Client to server: the map's volley controls. A byte action ({@link #VOLLEY_SIMULTANEOUS}, {@link #VOLLEY_IMPACT} or
     * {@link #VOLLEY_STOP}); for the two start actions a varint count (at most {@link #MAX_VOLLEY_CANNONS}), that many cannons as
     * x, y, z ints and a varint generation, then the picked column as two ints (x, z). Answered with {@link #FIRE_RESULT}.
     */
    public static final Identifier VOLLEY_REQUEST = new Identifier(ArtilleryOptics.MOD_ID, "coordinator_volley_request");
    public static final byte VOLLEY_SIMULTANEOUS = 0;
    public static final byte VOLLEY_IMPACT = 1;
    public static final byte VOLLEY_STOP = 2;
    public static final int MAX_VOLLEY_CANNONS = 64;

    /** Fire the selected cannon now, where it points. */
    public static final byte FIRE_NOW = 0;
    /** Plan the picked column for the selected cannon, turn to it and fire once in position. */
    public static final byte FIRE_AT_PICK = 1;
    /**
     * The {@link #FIRE_RESULT} prefix that refuses a first AIM + FIRE whose arc runs through light cover and asks the operator to
     * press again; the screen keys the acceptance off this prefix.
     */
    public static final String COVER_PROMPT = "COVER ON ARC";

    private CoordinatorNetworking() {}
}
