// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import net.minecraft.util.Identifier;

public final class SightNetworking {
    /** Server to client: {@link SightState}, sent a few times a second to players holding a linked sight. */
    public static final Identifier STATE = new Identifier(ArtilleryOptics.MOD_ID, "sight_state");
    /** Server to client: {@link ProbeResults} of the mount's current salvo, sent when they change and while probes fly. */
    public static final Identifier PROBE_RESULTS = new Identifier(ArtilleryOptics.MOD_ID, "probe_results");
    /** Client to server: request a probe salvo for the held sight's linked mount. Carries no payload. */
    public static final Identifier PROBE_REQUEST = new Identifier(ArtilleryOptics.MOD_ID, "probe_request");

    /** Client to server: the player sneak-used the Designator and wants the upgrade screen. No payload. */
    public static final Identifier OPEN_UPGRADE = new Identifier(ArtilleryOptics.MOD_ID, "open_upgrade");
    /** Server to client: {@link UpgradeInfo}. Opens (or refreshes) the upgrade screen. */
    public static final Identifier UPGRADE_INFO = new Identifier(ArtilleryOptics.MOD_ID, "upgrade_info");
    /** Client to server: buy a target tier (varint ordinal). The server re-checks everything. */
    public static final Identifier UPGRADE_BUY = new Identifier(ArtilleryOptics.MOD_ID, "upgrade_buy");

    /** Client to server: three doubles (x, y, z), the rangefinder point the player wants solved as a target. The server validates and answers with {@link #TARGET_RESULT}. */
    public static final Identifier TARGET_REQUEST = new Identifier(ArtilleryOptics.MOD_ID, "target_request");
    /** Server to client: target id (string), up to 16 compact solution lines (strings), then the target x, y, z (doubles). */
    public static final Identifier TARGET_RESULT = new Identifier(ArtilleryOptics.MOD_ID, "target_result");

    private SightNetworking() {}
}
