// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks the generation of every cannon mount position per world. Rules:
 * <ul>
 * <li>the first time an assembled cannon is seen at a position it is generation 1;</li>
 * <li>rotating (pitch, yaw) or being observed again while still assembled keeps the identity;</li>
 * <li>disassembly makes the current identity invalid (and so everything bound to it);</li>
 * <li>assembling again at that position gives the next generation, never reusing an old one.</li>
 * </ul>
 * Pure bookkeeping; the Minecraft layer decides when a position is observed as assembled or disassembled.
 */
public final class CannonIdentityRegistry {
    public record Entry(String dimension, int x, int y, int z, int generation, boolean assembled) {}

    private final Map<String, Entry> entries = new HashMap<>();

    private static String key(String dimension, int x, int y, int z) {
        return dimension + "|" + x + "|" + y + "|" + z;
    }

    /** A cannon is assembled at this mount. Returns its current identity (a new generation if it was disassembled). */
    public CannonIdentity observeAssembled(String dimension, int x, int y, int z) {
        String k = key(dimension, x, y, z);
        Entry known = entries.get(k);
        Entry updated;
        if (known == null) updated = new Entry(dimension, x, y, z, 1, true);
        else if (known.assembled()) updated = known;
        else updated = new Entry(dimension, x, y, z, known.generation() + 1, true);
        entries.put(k, updated);
        return identity(updated);
    }

    /** The cannon at this mount is gone. Returns the identity that just became invalid, or null if none was active. */
    public CannonIdentity observeDisassembled(String dimension, int x, int y, int z) {
        String k = key(dimension, x, y, z);
        Entry known = entries.get(k);
        if (known == null || !known.assembled()) return null;
        entries.put(k, new Entry(dimension, x, y, z, known.generation(), false));
        return identity(known);
    }

    /** The identity of the cannon currently assembled at this mount, or null when none is (never assembled, or disassembled). */
    public CannonIdentity current(String dimension, int x, int y, int z) {
        Entry known = entries.get(key(dimension, x, y, z));
        return known != null && known.assembled() ? identity(known) : null;
    }

    /** True only for the current generation of a cannon that is currently assembled. */
    public boolean isValid(CannonIdentity identity) {
        Entry known = entries.get(key(identity.dimension(), identity.x(), identity.y(), identity.z()));
        return known != null && known.assembled() && known.generation() == identity.generation();
    }

    /** All entries, for persistence. */
    public List<Entry> entries() {
        return new ArrayList<>(entries.values());
    }

    public void restore(List<Entry> saved) {
        entries.clear();
        for (Entry e : saved) entries.put(key(e.dimension(), e.x(), e.y(), e.z()), e);
    }

    private static CannonIdentity identity(Entry e) {
        return new CannonIdentity(e.dimension(), e.x(), e.y(), e.z(), e.generation());
    }
}
