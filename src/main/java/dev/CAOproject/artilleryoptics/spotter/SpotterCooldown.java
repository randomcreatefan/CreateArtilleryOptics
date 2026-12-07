// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter;

import java.util.HashMap;
import java.util.Map;

/** Five second cooldown per Spotter (by id), in world ticks. Not persisted: a restart resets it. */
public final class SpotterCooldown {
    public static final int COOLDOWN_TICKS = 100;

    private final Map<String, Long> nextUse = new HashMap<>();

    /** True and starts the cooldown when the Spotter may be used at {@code nowTick}; false and changes nothing otherwise. */
    public boolean tryUse(String spotterId, long nowTick) {
        Long next = nextUse.get(spotterId);
        if (next != null && nowTick < next) return false;
        nextUse.put(spotterId, nowTick + COOLDOWN_TICKS);
        return true;
    }

    public int remainingTicks(String spotterId, long nowTick) {
        Long next = nextUse.get(spotterId);
        return next == null ? 0 : (int) Math.max(0, next - nowTick);
    }
}
