// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Completed observations, keyed by cannon (mount key). Lifecycle rules:
 * <ul>
 * <li>an observation is LIVE for {@link #LIVE_TICKS} (30 s) after the probe landed, then STALE;</li>
 * <li>it is removed {@link #REMOVE_TICKS} (5 min) after landing; a new salvo does not remove it;</li>
 * <li>it does not depend on the probe simulation that made it.</li>
 * </ul>
 * Times are world ticks. Not persisted: this is short-term pre-fire verification data.
 */
public final class ReconStore {
    public static final long LIVE_TICKS = 30L * 20L;
    public static final long REMOVE_TICKS = 5L * 60L * 20L;

    public enum Freshness { LIVE, STALE }

    private final Map<String, List<SphereObservation>> byCannon = new HashMap<>();
    private final Map<String, Integer> salvoOfCannon = new HashMap<>();
    private final Map<String, Long> versions = new HashMap<>();
    private long versionCounter;

    public void add(SphereObservation observation) {
        byCannon.computeIfAbsent(observation.mountKey(), key -> new ArrayList<>()).add(observation);
        touch(observation.mountKey());
    }

    /**
     * Tells the store which salvo a cannon is on. A new salvo no longer deletes anything: earlier observations stay until
     * they expire ({@link #REMOVE_TICKS}) or the store is cleared.
     */
    public void onSalvo(String mountKey, int salvoId) {
        salvoOfCannon.put(mountKey, salvoId);
    }

    public void clearCannon(String mountKey) {
        List<SphereObservation> removed = byCannon.remove(mountKey);
        if (removed != null && !removed.isEmpty()) touch(mountKey);
    }

    /** Removes every observation and forgets every cannon's salvo. Used when reconnaissance is switched off. */
    public void clearAll() {
        for (String key : new ArrayList<>(byCannon.keySet())) clearCannon(key);
        salvoOfCannon.clear();
    }

    /** Removes observations older than {@link #REMOVE_TICKS}. Returns how many were removed. */
    public int expire(long nowTick) {
        int removedTotal = 0;
        Iterator<Map.Entry<String, List<SphereObservation>>> cannons = byCannon.entrySet().iterator();
        while (cannons.hasNext()) {
            Map.Entry<String, List<SphereObservation>> entry = cannons.next();
            int before = entry.getValue().size();
            entry.getValue().removeIf(o -> nowTick - o.createdTick() > REMOVE_TICKS);
            int removed = before - entry.getValue().size();
            if (removed > 0) {
                removedTotal += removed;
                touch(entry.getKey());
            }
            if (entry.getValue().isEmpty()) cannons.remove();
        }
        return removedTotal;
    }

    /** Observations of one cannon, ordered by probe id (launch order). A copy: callers cannot modify the store. */
    public List<SphereObservation> observations(String mountKey) {
        List<SphereObservation> list = byCannon.get(mountKey);
        if (list == null) return List.of();
        List<SphereObservation> copy = new ArrayList<>(list);
        copy.sort(Comparator.comparingInt(SphereObservation::probeId));
        return copy;
    }

    /** Changes whenever the cannon's visible observations change. 0 for a cannon that never had any. */
    public long version(String mountKey) {
        return versions.getOrDefault(mountKey, 0L);
    }

    public static Freshness freshness(SphereObservation observation, long nowTick) {
        return nowTick - observation.createdTick() <= LIVE_TICKS ? Freshness.LIVE : Freshness.STALE;
    }

    private void touch(String mountKey) {
        versions.put(mountKey, ++versionCounter);
    }
}
