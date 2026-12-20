// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator;

import java.util.HashMap;
import java.util.Map;

/**
 * Remembers which designations through light cover have been offered but not yet accepted, so ordering a covered arc needs the
 * same command twice. Pure bookkeeping: the caller (the Coordinator command) decides what offering and accepting mean and what
 * the operator is told. An offer expires, so it cannot be accepted much later against terrain that may have changed, and one
 * acceptance is consumed by one order: every covered designation needs its own repeat.
 */
public final class PendingAccepts {
    /** How long an offer can still be accepted after it was made: 600 ticks = 30 seconds. */
    public static final long TTL_TICKS = 600;

    private static final Map<String, Long> PENDING = new HashMap<>();

    private PendingAccepts() {}

    /**
     * Offers {@code key} for acceptance: the first call records it and returns false (the caller asks the operator to repeat the
     * command); a second call for the same key before the offer expires returns true and consumes it, and the caller proceeds.
     * An expired offer is silently replaced by a fresh one.
     */
    public static synchronized boolean accept(String key, long now) {
        prune(now);
        Long until = PENDING.remove(key);
        if (until != null && now <= until) return true;
        PENDING.put(key, now + TTL_TICKS);
        return false;
    }

    /** Forgets expired offers, so the table only ever holds live ones. */
    private static void prune(long now) {
        PENDING.values().removeIf(until -> now > until);
    }

    /** Test introspection: how many offers are live. */
    static int size() { return PENDING.size(); }

    /** Test hook: empties the table. */
    static void clear() { PENDING.clear(); }
}
