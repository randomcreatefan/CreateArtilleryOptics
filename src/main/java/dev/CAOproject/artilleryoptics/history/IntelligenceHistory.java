// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.recon.GridCodec;

/**
 * Intelligence history of one Coordinator (M9): terrain observations kept per fixed 100 x 100 block cell, as the latest full map
 * plus timestamped reverse diffs of older versions (see {@link HistoryCell}). Pure, no Minecraft classes.
 *
 * Rules:
 * <ul>
 * <li>an observation updates only what it knows: an unknown column never erases knowledge, and a column reported as "nothing
 * exposed" never replaces a known surface (it only says nothing was exposed within that sphere); a newer surface replaces an
 * older one, and the old value stays recoverable from the diffs;</li>
 * <li>an observation that changes or refines the cell creates a new version; one that only agrees with it corroborates the
 * current version (a counter and a timestamp, no new version);</li>
 * <li>a changed version whose provenance differs from the previous version's is flagged as a discrepancy; nothing is overwritten
 * silently and every version keeps its provenance and source;</li>
 * <li>site survey (provenance SITE) changes are folded into the latest version when that is already a SITE one, keeping the
 * reverse diff back to what was there before the first survey change: a base that is being built on and surveyed continuously
 * would otherwise use up the retained versions in minutes and push probe and Spotter versions out;</li>
 * <li>retention: {@link #MAX_VERSIONS} versions per cell and {@link #MAX_CELLS} cells; beyond that the oldest version of a cell,
 * or the least recently touched cell, is dropped.</li>
 * </ul>
 */
public final class IntelligenceHistory {
    public static final int CELL_SIZE = 100;
    public static final int MAX_VERSIONS = 5;
    public static final int MAX_CELLS = 200;

    /** AMENDED: a site survey changed the cell but the latest version is already a SITE one, so it was updated in place (no new version). */
    public enum Kind { NEW_CELL, NEW_VERSION, CORROBORATED, NOTHING, AMENDED }

    public record Update(int cellX, int cellZ, Kind kind, int version, int changed, int refined, boolean discrepancy) {}

    private final Map<Long, HistoryCell> cells = new LinkedHashMap<>();

    private static long key(int cellX, int cellZ) { return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL); }

    public static int cellOf(int worldCoordinate) { return Math.floorDiv(worldCoordinate, CELL_SIZE); }

    public static int localIndex(int worldX, int worldZ) {
        return Math.floorMod(worldX, CELL_SIZE) * CELL_SIZE + Math.floorMod(worldZ, CELL_SIZE);
    }

    public HistoryCell cell(int cellX, int cellZ) { return cells.get(key(cellX, cellZ)); }

    public List<HistoryCell> cells() { return new ArrayList<>(cells.values()); }

    /** Restores a saved cell (persistence). */
    public void restore(HistoryCell cell) { cells.put(key(cell.cellX(), cell.cellZ()), cell); }

    // ------------------------------------------------------------------ merging

    private static int rank(int value) {
        if (value == HistoryCell.ABSENT) return 0;
        if (value == 0) return 1; // unknown
        if (value == 1) return 2; // nothing exposed
        return 3;                 // a surface
    }

    /** Value after merging an incoming reading into an existing one (see the class rules). */
    static int merge(int existing, int incoming) {
        int re = rank(existing);
        int ri = rank(incoming);
        if (ri > re) return incoming;
        if (ri == re && ri == 3) return incoming; // the newer surface wins
        return existing;
    }

    public List<Update> record(HistoryObservation observation) {
        ColumnGrid grid = observation.grid();
        Map<Long, Map<Integer, Integer>> buckets = new LinkedHashMap<>();
        for (int dx = 0; dx < grid.sizeX(); dx++) {
            for (int dz = 0; dz < grid.sizeZ(); dz++) {
                int x = grid.originX() + dx;
                int z = grid.originZ() + dz;
                int encoded = GridCodec.encode(grid.top()[dx * grid.sizeZ() + dz]);
                buckets.computeIfAbsent(key(cellOf(x), cellOf(z)), k -> new HashMap<>()).put(localIndex(x, z), encoded);
            }
        }
        List<Update> updates = new ArrayList<>();
        for (Map.Entry<Long, Map<Integer, Integer>> bucket : buckets.entrySet()) {
            int cx = (int) (bucket.getKey() >> 32);
            int cz = (int) (long) bucket.getKey();
            updates.add(apply(cx, cz, bucket.getValue(), observation));
        }
        return updates;
    }

    private Update apply(int cx, int cz, Map<Integer, Integer> incoming, HistoryObservation observation) {
        HistoryCell cell = cells.get(key(cx, cz));
        boolean anyKnown = incoming.values().stream().anyMatch(v -> rank(v) >= 2);
        if (cell == null) {
            if (!anyKnown) return new Update(cx, cz, Kind.NOTHING, 0, 0, 0, false);
            cell = new HistoryCell(cx, cz);
            evictIfFull();
            cells.put(key(cx, cz), cell);
            for (Map.Entry<Integer, Integer> e : incoming.entrySet()) if (rank(e.getValue()) >= 2) cell.latest().put(e.getKey(), e.getValue());
            cell.versions().add(new HistoryCell.Version(cell.nextVersion(), observation.tick(), observation.provenance(), observation.source(),
                null, 0, 0, false, 0, observation.tick()));
            cell.setNextVersion(cell.nextVersion() + 1);
            cell.setLastTouchedTick(observation.tick());
            return new Update(cx, cz, Kind.NEW_CELL, 1, 0, 0, false);
        }

        Map<Integer, Integer> undo = new HashMap<>();
        int changed = 0;
        int refined = 0;
        int agreed = 0;
        for (Map.Entry<Integer, Integer> e : incoming.entrySet()) {
            int before = cell.latest().getOrDefault(e.getKey(), HistoryCell.ABSENT);
            int after = merge(before, e.getValue());
            if (after == before) {
                if (rank(e.getValue()) >= 2 && e.getValue() == before) agreed++;
                continue;
            }
            undo.put(e.getKey(), before);
            if (rank(before) == 3 && rank(after) == 3) changed++; else refined++;
        }
        cell.setLastTouchedTick(observation.tick());
        if (undo.isEmpty()) {
            if (agreed == 0) return new Update(cx, cz, Kind.NOTHING, cell.latestVersion().number(), 0, 0, false);
            cell.latestVersion().corroborate(observation.tick());
            return new Update(cx, cz, Kind.CORROBORATED, cell.latestVersion().number(), 0, 0, false);
        }
        if (observation.provenance() == Provenance.SITE && cell.latestVersion().provenance() == Provenance.SITE) {
            HistoryCell.Version top = cell.latestVersion();
            for (Map.Entry<Integer, Integer> e : undo.entrySet()) {
                cell.latest().put(e.getKey(), merge(e.getValue(), incoming.get(e.getKey())));
                if (top.undo() != null) top.undo().putIfAbsent(e.getKey(), e.getValue()); // the value before the first survey change stays recoverable
            }
            top.amended(observation.tick());
            return new Update(cx, cz, Kind.AMENDED, top.number(), changed, refined, false);
        }
        for (Map.Entry<Integer, Integer> e : undo.entrySet()) cell.latest().put(e.getKey(), merge(e.getValue(), incoming.get(e.getKey())));
        boolean discrepancy = changed > 0 && cell.latestVersion().provenance() != observation.provenance();
        int number = cell.nextVersion();
        cell.setNextVersion(number + 1);
        cell.versions().add(new HistoryCell.Version(number, observation.tick(), observation.provenance(), observation.source(),
            undo, changed, refined, discrepancy, 0, observation.tick()));
        cell.trim(MAX_VERSIONS);
        return new Update(cx, cz, Kind.NEW_VERSION, number, changed, refined, discrepancy);
    }

    private void evictIfFull() {
        while (cells.size() >= MAX_CELLS) {
            Long oldest = null;
            long oldestTick = Long.MAX_VALUE;
            for (Map.Entry<Long, HistoryCell> e : cells.entrySet()) {
                if (e.getValue().lastTouchedTick() < oldestTick) {
                    oldestTick = e.getValue().lastTouchedTick();
                    oldest = e.getKey();
                }
            }
            if (oldest == null) return;
            cells.remove(oldest);
        }
    }

    // --------------------------------------------------------------- comparison

    /** Compares two retained versions of a cell (typically the latest against an older one). Null when either is not retained. */
    public Comparison compare(int cellX, int cellZ, int newerVersion, int olderVersion) {
        HistoryCell cell = cell(cellX, cellZ);
        if (cell == null) return null;
        Map<Integer, Integer> newer = cell.reconstruct(newerVersion);
        Map<Integer, Integer> older = cell.reconstruct(olderVersion);
        if (newer == null || older == null) return null;
        int unchanged = 0;
        int changed = 0;
        int refined = 0;
        List<Comparison.ChangedColumn> samples = new ArrayList<>();
        java.util.Set<Integer> all = new java.util.TreeSet<>(newer.keySet());
        all.addAll(older.keySet());
        for (int index : all) {
            int a = older.getOrDefault(index, HistoryCell.ABSENT);
            int b = newer.getOrDefault(index, HistoryCell.ABSENT);
            if (a == b) { unchanged++; continue; }
            if (rank(a) == 3 && rank(b) == 3) {
                changed++;
                if (samples.size() < 20) samples.add(new Comparison.ChangedColumn(index / CELL_SIZE, index % CELL_SIZE,
                    GridCodec.decode(a), GridCodec.decode(b)));
            } else {
                refined++;
            }
        }
        return new Comparison(newerVersion, versionTick(cell, newerVersion), olderVersion, versionTick(cell, olderVersion),
            unchanged, changed, refined, samples);
    }

    private static long versionTick(HistoryCell cell, int number) {
        for (HistoryCell.Version v : cell.versions()) if (v.number() == number) return v.tick();
        return -1;
    }
}
