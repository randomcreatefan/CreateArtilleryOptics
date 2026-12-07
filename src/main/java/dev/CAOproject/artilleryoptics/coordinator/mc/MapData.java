// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.PacketByteBuf;

/**
 * Everything the Coordinator map draws, computed on the server for one dimension: the registered cannons with their verified (or
 * stale last-known) state, bearing and reach, and the latest column map of each history cell. The client only displays it.
 * Column pairs are (local index, GridCodec value). NOT compiled or tested through Loom yet.
 */
public record MapData(String coordinatorId, String dimension, long worldTick, List<Cannon> cannons, List<Cell> cells, List<Marker> markers) {
    private static final int MAX_CANNONS = 1024;
    private static final int MAX_CELLS = 256;
    private static final int MAX_PAIRS = 12000;
    private static final int MAX_MARKERS = 1024;

    /** {@code state} is a CannonState ordinal; {@code bearing} is NaN and {@code reach} is negative when unknown. */
    public record Cannon(int x, int y, int z, int generation, int state, boolean stale, float bearing, float reach) {}

    /** A Spotter deployment: where a player stood when they scanned, and how many real minutes it has left before it expires. */
    public record Marker(int x, int y, int z, int minutesLeft) {}

    /** {@code tick} is when the cell was last confirmed; {@code provenance} is a Provenance ordinal of the latest version. */
    public record Cell(int cellX, int cellZ, int provenance, long tick, int version, boolean discrepancy, int[] pairs) {}

    public void write(PacketByteBuf buf) {
        buf.writeString(coordinatorId, 32);
        buf.writeString(dimension, 128);
        buf.writeLong(worldTick);
        buf.writeVarInt(cannons.size());
        for (Cannon c : cannons) {
            buf.writeInt(c.x());
            buf.writeInt(c.y());
            buf.writeInt(c.z());
            buf.writeVarInt(c.generation());
            buf.writeByte(c.state());
            buf.writeBoolean(c.stale());
            buf.writeFloat(c.bearing());
            buf.writeFloat(c.reach());
        }
        buf.writeVarInt(cells.size());
        for (Cell c : cells) {
            buf.writeInt(c.cellX());
            buf.writeInt(c.cellZ());
            buf.writeByte(c.provenance());
            buf.writeLong(c.tick());
            buf.writeVarInt(c.version());
            buf.writeBoolean(c.discrepancy());
            buf.writeVarInt(c.pairs().length / 2);
            for (int v : c.pairs()) buf.writeVarInt(v);
        }
        buf.writeVarInt(markers.size());
        for (Marker m : markers) {
            buf.writeInt(m.x());
            buf.writeInt(m.y());
            buf.writeInt(m.z());
            buf.writeVarInt(m.minutesLeft());
        }
    }

    public static MapData read(PacketByteBuf buf) {
        String id = buf.readString(32);
        String dimension = buf.readString(128);
        long tick = buf.readLong();
        int cannonCount = Math.min(buf.readVarInt(), MAX_CANNONS);
        List<Cannon> cannons = new ArrayList<>();
        for (int i = 0; i < cannonCount; i++) {
            cannons.add(new Cannon(buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readByte(), buf.readBoolean(),
                buf.readFloat(), buf.readFloat()));
        }
        int cellCount = Math.min(buf.readVarInt(), MAX_CELLS);
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < cellCount; i++) {
            int cellX = buf.readInt();
            int cellZ = buf.readInt();
            int provenance = buf.readByte();
            long cellTick = buf.readLong();
            int version = buf.readVarInt();
            boolean discrepancy = buf.readBoolean();
            int pairCount = Math.min(buf.readVarInt(), MAX_PAIRS);
            int[] pairs = new int[pairCount * 2];
            for (int p = 0; p < pairs.length; p++) pairs[p] = buf.readVarInt();
            cells.add(new Cell(cellX, cellZ, provenance, cellTick, version, discrepancy, pairs));
        }
        int markerCount = Math.min(buf.readVarInt(), MAX_MARKERS);
        List<Marker> markers = new ArrayList<>();
        for (int i = 0; i < markerCount; i++) markers.add(new Marker(buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()));
        return new MapData(id, dimension, tick, cannons, cells, markers);
    }

    public static int maxPairsPerCell() { return MAX_PAIRS; }
    public static int maxCells() { return MAX_CELLS; }
}
