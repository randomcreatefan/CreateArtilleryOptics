// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.PacketByteBuf;

/** Server-to-client copy of one cannon's observations, ready to draw. Computed on the server; the client only displays it. */
public record ReconView(List<Sphere> spheres) {
    public static final ReconView EMPTY = new ReconView(List.of());

    public record Sphere(
        int probeId, int salvoId, boolean live, int ageSeconds,
        float x, float y, float z,
        int surfaceBlocks, int unbreakableBlocks, int unknownBlocks, int totalBlocks,
        List<String> blockTypes,
        float medianHardness, float medianBlastResistance, float medianCbcToughness, float medianCbcHardness
    ) {}

    public void write(PacketByteBuf buf) {
        buf.writeVarInt(spheres.size());
        for (Sphere s : spheres) {
            buf.writeVarInt(s.probeId());
            buf.writeVarInt(s.salvoId());
            buf.writeBoolean(s.live());
            buf.writeVarInt(s.ageSeconds());
            buf.writeFloat(s.x());
            buf.writeFloat(s.y());
            buf.writeFloat(s.z());
            buf.writeVarInt(s.surfaceBlocks());
            buf.writeVarInt(s.unbreakableBlocks());
            buf.writeVarInt(s.unknownBlocks());
            buf.writeVarInt(s.totalBlocks());
            buf.writeVarInt(s.blockTypes().size());
            for (String type : s.blockTypes()) buf.writeString(type, 128);
            buf.writeFloat(s.medianHardness());
            buf.writeFloat(s.medianBlastResistance());
            buf.writeFloat(s.medianCbcToughness());
            buf.writeFloat(s.medianCbcHardness());
        }
    }

    public static ReconView read(PacketByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 256);
        List<Sphere> spheres = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int probeId = buf.readVarInt();
            int salvoId = buf.readVarInt();
            boolean live = buf.readBoolean();
            int age = buf.readVarInt();
            float x = buf.readFloat();
            float y = buf.readFloat();
            float z = buf.readFloat();
            int surface = buf.readVarInt();
            int unbreakable = buf.readVarInt();
            int unknown = buf.readVarInt();
            int total = buf.readVarInt();
            int typeCount = Math.min(buf.readVarInt(), 512);
            List<String> types = new ArrayList<>();
            for (int t = 0; t < typeCount; t++) types.add(buf.readString(128));
            spheres.add(new Sphere(probeId, salvoId, live, age, x, y, z, surface, unbreakable, unknown, total, types,
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        return new ReconView(spheres);
    }
}
