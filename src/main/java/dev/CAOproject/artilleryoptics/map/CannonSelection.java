// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.map;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which cannons are selected on the Coordinator map. Cannons are named by a key string (the map uses x, y, z and generation), so
 * a selection survives a refresh that reorders the list. A plain click selects one cannon; an additive click (shift or ctrl)
 * adds it or, if it is already selected, removes it. The primary is the cannon last added: it is the one the single-cannon
 * controls (FIRE, the side panel, the reference height) act on. Insertion order is kept, which is the order a volley lists them.
 * Pure and unit-tested in map/MapSelfTest.
 */
public final class CannonSelection {
    private final LinkedHashSet<String> keys = new LinkedHashSet<>();
    private String primary;

    public boolean contains(String key) { return keys.contains(key); }

    public int size() { return keys.size(); }

    public boolean isEmpty() { return keys.isEmpty(); }

    /** The selected keys in the order they were added. */
    public List<String> keys() { return new ArrayList<>(keys); }

    /** The cannon the single-cannon controls act on, or null when nothing is selected. */
    public String primary() { return primary; }

    public void clear() {
        keys.clear();
        primary = null;
    }

    /** A click on a cannon. Not additive: it becomes the only one selected. Additive: it is toggled. */
    public void clickCannon(String key, boolean additive) {
        if (!additive) {
            clear();
            keys.add(key);
            primary = key;
        } else if (keys.remove(key)) {
            if (key.equals(primary)) primary = keys.isEmpty() ? null : lastKey();
        } else {
            keys.add(key);
            primary = key;
        }
    }

    /** A click on empty map: clears the selection unless it is additive. */
    public void clickEmpty(boolean additive) {
        if (!additive) clear();
    }

    /** Selects exactly these cannons (the last one is the primary). */
    public void selectAll(Collection<String> all) {
        clear();
        keys.addAll(all);
        primary = keys.isEmpty() ? null : lastKey();
    }

    /** After a refresh: drops cannons that are no longer there. */
    public void retain(Collection<String> valid) {
        keys.retainAll(new LinkedHashSet<>(valid));
        if (primary != null && !keys.contains(primary)) primary = keys.isEmpty() ? null : lastKey();
    }

    private String lastKey() {
        String last = null;
        for (String k : keys) last = k;
        return last;
    }

    /** The selected keys as an unmodifiable set, for membership tests. */
    public Set<String> asSet() { return java.util.Collections.unmodifiableSet(keys); }
}
