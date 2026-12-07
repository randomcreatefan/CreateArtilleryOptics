// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter;

import java.util.ArrayList;
import java.util.List;

/**
 * The Spotter observation log and deployment markers of one Coordinator (M8), pure state.
 * <ul>
 * <li>at most {@link #MAX_OBSERVATIONS} observations are kept, the oldest dropped first;</li>
 * <li>a deployment marker lasts {@link #MARKER_LIFETIME_MILLIS} of real elapsed time (three in-game days, 60 real minutes), so sleeping,
 * /time set and tick warping do not matter; downtime counts toward expiry and a changed system clock shifts it;</li>
 * <li>markers can be cleared one by one or all at once, and clearing or expiry never touches the observations.</li>
 * </ul>
 */
public final class SpotterLog {
    public static final int MAX_OBSERVATIONS = 200;
    public static final long MARKER_LIFETIME_MILLIS = 60L * 60L * 1000L;

    private final List<SpotterObservation> observations = new ArrayList<>();
    private final List<DeploymentMarker> markers = new ArrayList<>();

    public void record(SpotterObservation observation, DeploymentMarker marker) {
        observations.add(observation);
        while (observations.size() > MAX_OBSERVATIONS) observations.remove(0);
        markers.add(marker);
    }

    /** Oldest first. A copy. */
    public List<SpotterObservation> observations() { return new ArrayList<>(observations); }

    /** Markers not yet expired at {@code nowMillis}, oldest first. A copy; does not remove anything. */
    public List<DeploymentMarker> activeMarkers(long nowMillis) {
        List<DeploymentMarker> active = new ArrayList<>();
        for (DeploymentMarker marker : markers) if (nowMillis - marker.wallMillis() < MARKER_LIFETIME_MILLIS) active.add(marker);
        return active;
    }

    /** Removes expired markers; returns how many. */
    public int expireMarkers(long nowMillis) {
        int before = markers.size();
        markers.removeIf(marker -> nowMillis - marker.wallMillis() >= MARKER_LIFETIME_MILLIS);
        return before - markers.size();
    }

    /** Clears one marker by its index in {@link #activeMarkers(long)}'s order at the moment of the call. */
    public boolean clearMarker(int index, long nowMillis) {
        List<DeploymentMarker> active = activeMarkers(nowMillis);
        if (index < 0 || index >= active.size()) return false;
        return markers.remove(active.get(index));
    }

    public int clearAllMarkers() {
        int cleared = markers.size();
        markers.clear();
        return cleared;
    }

    /** All stored markers including expired ones not yet swept (persistence). */
    public List<DeploymentMarker> storedMarkers() { return new ArrayList<>(markers); }

    public void restore(List<SpotterObservation> savedObservations, List<DeploymentMarker> savedMarkers) {
        observations.clear();
        observations.addAll(savedObservations);
        markers.clear();
        markers.addAll(savedMarkers);
    }
}
