// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.recon.ColumnGrid;
import dev.CAOproject.artilleryoptics.recon.GridCodec;
import dev.CAOproject.artilleryoptics.recon.SphereObservation;
import dev.CAOproject.artilleryoptics.recon.TerrainMap;
import net.minecraft.network.PacketByteBuf;

/**
 * Server-to-client column grids of one cannon's observations, sent once per change (a landing, a clear, an expiry), not
 * every few ticks. Each grid is at most 21 x 21 columns; unknown and empty columns cost one byte. The client merges them
 * into a {@link TerrainMap} for the radar and the slice. NOT compiled or tested through Loom yet.
 */
public final class ReconGrids {
    private static final int MAX_GRIDS = 256;
    private static final int MAX_SIDE = 32;

    public record Entry(long createdTick, ColumnGrid grid) {}

    private ReconGrids() {}

    public static void write(PacketByteBuf buf, List<SphereObservation> observations) {
        buf.writeVarInt(observations.size());
        for (SphereObservation observation : observations) {
            ColumnGrid grid = observation.scan().columns();
            buf.writeLong(observation.createdTick());
            buf.writeInt(grid.originX());
            buf.writeInt(grid.originZ());
            buf.writeVarInt(grid.sizeX());
            buf.writeVarInt(grid.sizeZ());
            for (int cell : grid.top()) buf.writeVarInt(GridCodec.encode(cell));
        }
    }

    public static List<Entry> read(PacketByteBuf buf) {
        int count = Math.min(buf.readVarInt(), MAX_GRIDS);
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long tick = buf.readLong();
            int originX = buf.readInt();
            int originZ = buf.readInt();
            int sizeX = Math.min(buf.readVarInt(), MAX_SIDE);
            int sizeZ = Math.min(buf.readVarInt(), MAX_SIDE);
            int[] top = new int[sizeX * sizeZ];
            for (int c = 0; c < top.length; c++) top[c] = GridCodec.decode(buf.readVarInt());
            entries.add(new Entry(tick, new ColumnGrid(originX, originZ, sizeX, sizeZ, top)));
        }
        return entries;
    }

    public static TerrainMap toMap(List<Entry> entries) {
        TerrainMap map = new TerrainMap();
        for (Entry entry : entries) map.add(entry.grid(), entry.createdTick());
        return map;
    }
}
