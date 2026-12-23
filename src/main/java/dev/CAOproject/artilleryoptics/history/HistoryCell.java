// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.history;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The history of one 100 x 100 block world cell: the latest full column map, and for every older retained version only the
 * reverse diff needed to get back to it (no full copy per version). Column values are {@link dev.CAOproject.artilleryoptics.recon.GridCodec}
 * encodings (0 unknown, 1 nothing exposed, y + 66 for a surface); a column that was never observed is absent.
 */
public final class HistoryCell {
    public static final int ABSENT = Integer.MIN_VALUE;

    /** One retained version. {@code undo} turns this version back into the previous retained one (null for the oldest retained). */
    public static final class Version {
        private final int number;
        private final long tick;
        private final Provenance provenance;
        private final String source;
        private Map<Integer, Integer> undo;
        private final int changedColumns;
        private final int refinedColumns;
        private final boolean discrepancy;
        private int corroborations;
        private long lastConfirmedTick;

        public Version(int number, long tick, Provenance provenance, String source, Map<Integer, Integer> undo,
                       int changedColumns, int refinedColumns, boolean discrepancy, int corroborations, long lastConfirmedTick) {
            this.number = number;
            this.tick = tick;
            this.provenance = provenance;
            this.source = source;
            this.undo = undo;
            this.changedColumns = changedColumns;
            this.refinedColumns = refinedColumns;
            this.discrepancy = discrepancy;
            this.corroborations = corroborations;
            this.lastConfirmedTick = lastConfirmedTick;
        }

        public int number() { return number; }
        public long tick() { return tick; }
        public Provenance provenance() { return provenance; }
        public String source() { return source; }
        public Map<Integer, Integer> undo() { return undo; }
        /** Columns whose surface height differs from the previous version: the terrain changed between the two observations. */
        public int changedColumns() { return changedColumns; }
        /** Columns that became better known (unknown to known, or nothing exposed to a surface). */
        public int refinedColumns() { return refinedColumns; }
        /** True when the data changed AND the provenance differs from the previous version's: flagged for a human to look at. */
        public boolean discrepancy() { return discrepancy; }
        /** Later observations that agreed with this version without changing it. */
        public int corroborations() { return corroborations; }
        public long lastConfirmedTick() { return lastConfirmedTick; }
        void dropUndo() { undo = null; }
        void corroborate(long tick) { corroborations++; lastConfirmedTick = Math.max(lastConfirmedTick, tick); }
        /** A site survey folded more changes into this (latest, SITE) version instead of making a new one. */
        void amended(long tick) { lastConfirmedTick = Math.max(lastConfirmedTick, tick); }
    }

    private final int cellX;
    private final int cellZ;
    private final Map<Integer, Integer> latest = new HashMap<>();
    private final List<Version> versions = new ArrayList<>();
    private int nextVersion = 1;
    private long lastTouchedTick;

    public HistoryCell(int cellX, int cellZ) {
        this.cellX = cellX;
        this.cellZ = cellZ;
    }

    public int cellX() { return cellX; }
    public int cellZ() { return cellZ; }
    public Map<Integer, Integer> latest() { return latest; }
    public List<Version> versions() { return versions; }
    public int nextVersion() { return nextVersion; }
    public void setNextVersion(int next) { nextVersion = next; }
    public long lastTouchedTick() { return lastTouchedTick; }
    public void setLastTouchedTick(long tick) { lastTouchedTick = tick; }

    public Version latestVersion() { return versions.isEmpty() ? null : versions.get(versions.size() - 1); }

    /**
     * The column map as it was at {@code versionNumber}, rebuilt from the latest by applying reverse diffs. Null when that version
     * is not retained (too old, or never existed).
     */
    public Map<Integer, Integer> reconstruct(int versionNumber) {
        int target = -1;
        for (int i = 0; i < versions.size(); i++) if (versions.get(i).number() == versionNumber) target = i;
        if (target < 0) return null;
        Map<Integer, Integer> columns = new HashMap<>(latest);
        for (int i = versions.size() - 1; i > target; i--) {
            Map<Integer, Integer> undo = versions.get(i).undo();
            if (undo == null) return null;
            for (Map.Entry<Integer, Integer> entry : undo.entrySet()) {
                if (entry.getValue() == ABSENT) columns.remove(entry.getKey());
                else columns.put(entry.getKey(), entry.getValue());
            }
        }
        return columns;
    }

    /** Keeps at most {@code max} versions; the oldest retained one loses its reverse diff because nothing before it is kept. */
    void trim(int max) {
        while (versions.size() > max) versions.remove(0);
        if (!versions.isEmpty()) versions.get(0).dropUndo();
    }
}
