// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Merges the column grids of several observations into one view of the terrain, for the radar and the vertical slice.
 * Overlapping regions merge: a surface beats "nothing exposed", which beats "unknown"; two different surfaces in the same
 * column resolve to the newer observation. A column no observation covers is UNAVAILABLE, which is never drawn as flat.
 */
public final class TerrainMap {
    public enum State { UNAVAILABLE, UNKNOWN, NO_SURFACE, SURFACE }

    public record Column(State state, int topY, long observedTick) {
        static final Column UNAVAILABLE = new Column(State.UNAVAILABLE, 0, 0);
    }

    /** One sample along a line, for the vertical slice. */
    public record Sample(double distance, Column column) {}

    private final Map<Long, Column> columns = new HashMap<>();

    public void add(SphereObservation observation) {
        add(observation.scan().columns(), observation.createdTick());
    }

    /** Merges one column grid observed at {@code tick}. The client uses this directly: it receives grids, not scans. */
    public void add(ColumnGrid grid, long tick) {
        for (int dx = 0; dx < grid.sizeX(); dx++) {
            for (int dz = 0; dz < grid.sizeZ(); dz++) {
                int x = grid.originX() + dx;
                int z = grid.originZ() + dz;
                int value = grid.top()[dx * grid.sizeZ() + dz];
                Column incoming = switch (value) {
                    case ColumnGrid.UNKNOWN -> new Column(State.UNKNOWN, 0, tick);
                    case ColumnGrid.NONE -> new Column(State.NO_SURFACE, 0, tick);
                    default -> new Column(State.SURFACE, value, tick);
                };
                columns.merge(key(x, z), incoming, TerrainMap::merge);
            }
        }
    }

    /** Merges one column given as a decoded grid value (ColumnGrid.UNKNOWN, ColumnGrid.NONE or a surface Y) observed at {@code tick}. */
    public void addColumn(int x, int z, int value, long tick) {
        Column incoming = switch (value) {
            case ColumnGrid.UNKNOWN -> new Column(State.UNKNOWN, 0, tick);
            case ColumnGrid.NONE -> new Column(State.NO_SURFACE, 0, tick);
            default -> new Column(State.SURFACE, value, tick);
        };
        columns.merge(key(x, z), incoming, TerrainMap::merge);
    }

    /** The better of two views of the same column, by the map's own merge rules (a surface beats nothing exposed beats unknown; newer surface wins). */
    public static Column best(Column a, Column b) { return merge(a, b); }

    private static Column merge(Column existing, Column incoming) {
        if (existing.state() == State.SURFACE && incoming.state() == State.SURFACE) {
            return incoming.observedTick() >= existing.observedTick() ? incoming : existing;
        }
        return rank(incoming.state()) > rank(existing.state()) ? incoming : existing;
    }

    private static int rank(State state) {
        return switch (state) {
            case UNAVAILABLE -> 0;
            case UNKNOWN -> 1;
            case NO_SURFACE -> 2;
            case SURFACE -> 3;
        };
    }

    public Column column(int x, int z) {
        return columns.getOrDefault(key(x, z), Column.UNAVAILABLE);
    }

    /** Samples the map every {@code step} blocks along the line from (x0, z0) to (x1, z1), inclusive of both ends. */
    public List<Sample> profile(double x0, double z0, double x1, double z1, double step) {
        List<Sample> samples = new ArrayList<>();
        double length = Math.hypot(x1 - x0, z1 - z0);
        if (length == 0.0 || step <= 0.0) {
            samples.add(new Sample(0.0, column((int) Math.floor(x0), (int) Math.floor(z0))));
            return samples;
        }
        int n = (int) Math.floor(length / step);
        for (int i = 0; i <= n; i++) samples.add(sampleAt(x0, z0, x1, z1, length, i * step));
        if (n * step < length) samples.add(sampleAt(x0, z0, x1, z1, length, length));
        return samples;
    }

    private Sample sampleAt(double x0, double z0, double x1, double z1, double length, double d) {
        double t = d / length;
        int x = (int) Math.floor(x0 + (x1 - x0) * t);
        int z = (int) Math.floor(z0 + (z1 - z0) * t);
        return new Sample(d, column(x, z));
    }

    /** Square block of columns for the radar, {@code size} x {@code size}, with (originX, originZ) as its low corner. */
    public Column[][] radar(int originX, int originZ, int size) {
        Column[][] grid = new Column[size][size];
        for (int dx = 0; dx < size; dx++) {
            for (int dz = 0; dz < size; dz++) grid[dx][dz] = column(originX + dx, originZ + dz);
        }
        return grid;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
