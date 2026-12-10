// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.PacketByteBuf;

/**
 * What a Designator's radar reads back from the Coordinators its cannon is registered on: the nearby history cells (latest column
 * map each, same wire format as the Coordinator map's cells) and the live Spotter deployment markers. Display only. NOT compiled or
 * tested through Loom yet.
 */
public record RadarIntel(List<MapData.Cell> cells, List<MapData.Marker> markers) {
    private static final int MAX_CELLS = 64;
    private static final int MAX_MARKERS = 256;
    public static final RadarIntel EMPTY = new RadarIntel(List.of(), List.of());

    public static int maxCells() { return MAX_CELLS; }

    public void write(PacketByteBuf buf) {
        buf.writeVarInt(cells.size());
        for (MapData.Cell c : cells) {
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
        for (MapData.Marker m : markers) {
            buf.writeInt(m.x());
            buf.writeInt(m.y());
            buf.writeInt(m.z());
            buf.writeVarInt(m.minutesLeft());
        }
    }

    public static RadarIntel read(PacketByteBuf buf) {
        int cellCount = Math.min(buf.readVarInt(), MAX_CELLS);
        List<MapData.Cell> cells = new ArrayList<>();
        for (int i = 0; i < cellCount; i++) {
            int cellX = buf.readInt();
            int cellZ = buf.readInt();
            int provenance = buf.readByte();
            long tick = buf.readLong();
            int version = buf.readVarInt();
            boolean discrepancy = buf.readBoolean();
            int pairCount = Math.min(buf.readVarInt(), MapData.maxPairsPerCell());
            int[] pairs = new int[pairCount * 2];
            for (int p = 0; p < pairs.length; p++) pairs[p] = buf.readVarInt();
            cells.add(new MapData.Cell(cellX, cellZ, provenance, tick, version, discrepancy, pairs));
        }
        int markerCount = Math.min(buf.readVarInt(), MAX_MARKERS);
        List<MapData.Marker> markers = new ArrayList<>();
        for (int i = 0; i < markerCount; i++) markers.add(new MapData.Marker(buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt()));
        return new RadarIntel(cells, markers);
    }
}
