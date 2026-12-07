// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Debounced front end for {@link CannonIdentityRegistry}. The Minecraft layer reports what it saw at a mount position; this
 * class decides when that becomes an identity change.
 * <ul>
 * <li>an assembled cannon seen at a position is accepted at once (a new generation if the old one had been invalidated);</li>
 * <li>a position that was assembled is only invalidated after {@link #MISSES_REQUIRED} consecutive "not assembled" reports,
 * so a contraption entity that is momentarily unavailable (chunk reload, world load) does not burn a generation;</li>
 * <li>a report of "assembled" resets the miss count; a position that was never assembled is never created by a miss;</li>
 * <li>nothing is reported for unloaded terrain: unknown stays unknown, the registry keeps its last state;</li>
 * <li>{@link #reportUnresolved}: the mount is loaded but its contraption cannot be resolved right now (entity not loaded, far
 * from the player). That is not evidence of disassembly: it never counts as a miss. If the mount is known to be running it
 * never invalidates; if that is not known, it invalidates only after {@link #UNRESOLVED_LIMIT} consecutive checks.</li>
 * </ul>
 * Pure bookkeeping, no Minecraft classes.
 */
public final class IdentityTracker {
    public static final int MISSES_REQUIRED = 3;
    /** Consecutive unresolved checks (one per second) before an unresolved mount whose running state is unknown is treated as gone. */
    public static final int UNRESOLVED_LIMIT = 1200;

    public enum Kind { NONE, ASSEMBLED, DISASSEMBLED }

    public record Change(Kind kind, CannonIdentity identity) {
        static final Change NONE = new Change(Kind.NONE, null);
    }

    private final CannonIdentityRegistry registry;
    private final Map<String, Integer> misses = new HashMap<>();
    private final Map<String, Integer> unresolved = new HashMap<>();

    public IdentityTracker(CannonIdentityRegistry registry) {
        this.registry = registry;
    }

    public CannonIdentityRegistry registry() { return registry; }

    private static String key(String dimension, int x, int y, int z) {
        return dimension + "|" + x + "|" + y + "|" + z;
    }

    /** One observation of a loaded mount position. */
    public Change report(String dimension, int x, int y, int z, boolean assembledNow) {
        String k = key(dimension, x, y, z);
        boolean knownAssembled = isAssembled(dimension, x, y, z);
        if (assembledNow) {
            misses.remove(k);
            unresolved.remove(k);
            if (knownAssembled) return Change.NONE;
            return new Change(Kind.ASSEMBLED, registry.observeAssembled(dimension, x, y, z));
        }
        if (!knownAssembled) return Change.NONE;
        unresolved.remove(k);
        int count = misses.merge(k, 1, Integer::sum);
        if (count < MISSES_REQUIRED) return Change.NONE;
        misses.remove(k);
        CannonIdentity gone = registry.observeDisassembled(dimension, x, y, z);
        return gone == null ? Change.NONE : new Change(Kind.DISASSEMBLED, gone);
    }

    /**
     * The mount is loaded but its contraption is not available. Never a miss: a tracked cannon stays assembled. {@code knownRunning}
     * true means the mount itself says it is running, so it can never time out; false means unknown, and then it times out after
     * {@link #UNRESOLVED_LIMIT} consecutive unresolved checks.
     */
    public Change reportUnresolved(String dimension, int x, int y, int z, boolean knownRunning) {
        String k = key(dimension, x, y, z);
        misses.remove(k);
        if (knownRunning || !isAssembled(dimension, x, y, z)) {
            unresolved.remove(k);
            return Change.NONE;
        }
        if (unresolved.merge(k, 1, Integer::sum) < UNRESOLVED_LIMIT) return Change.NONE;
        unresolved.remove(k);
        CannonIdentity gone = registry.observeDisassembled(dimension, x, y, z);
        return gone == null ? Change.NONE : new Change(Kind.DISASSEMBLED, gone);
    }

    public boolean isAssembled(String dimension, int x, int y, int z) {
        for (CannonIdentityRegistry.Entry e : registry.entries()) {
            if (e.assembled() && e.x() == x && e.y() == y && e.z() == z && e.dimension().equals(dimension)) return true;
        }
        return false;
    }

    /** Current identity of an assembled cannon at the position, or null when none is known to be assembled there. */
    public CannonIdentity current(String dimension, int x, int y, int z) {
        for (CannonIdentityRegistry.Entry e : registry.entries()) {
            if (e.assembled() && e.x() == x && e.y() == y && e.z() == z && e.dimension().equals(dimension)) {
                return new CannonIdentity(e.dimension(), e.x(), e.y(), e.z(), e.generation());
            }
        }
        return null;
    }

    /** Positions currently believed assembled, for the periodic recheck. */
    public List<CannonIdentityRegistry.Entry> assembledEntries() {
        List<CannonIdentityRegistry.Entry> list = new ArrayList<>();
        for (CannonIdentityRegistry.Entry e : registry.entries()) if (e.assembled()) list.add(e);
        return list;
    }

    /** Drops pending miss counts (a restored registry starts with none). */
    public void clearMisses() { misses.clear(); unresolved.clear(); }
}
