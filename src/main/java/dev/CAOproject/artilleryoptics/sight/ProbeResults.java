// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.sim.ProbeFlight;
import net.minecraft.network.PacketByteBuf;

/**
 * Server-to-client results of the current probe salvo, expressed as a side view along the salvo's own firing line:
 * x is horizontal distance from the muzzle along the bore heading, y is height relative to the muzzle.
 * Computed on the server; the client only draws it. {@link #EMPTY} means "nothing to show".
 */
public record ProbeResults(
    boolean present,
    int salvoId,
    /** Muzzle position of the salvo (the zero of every path and of the slice). */
    float originX, float originY, float originZ,
    /** Horizontal unit heading of the salvo (x, z). */
    float headingX, float headingZ,
    List<ProbePath> probes,
    /** Width in blocks of one terrain bin. */
    int terrainBinBlocks,
    /** Highest observed terrain surface per bin, relative to the muzzle; NaN = never observed (unknown, not clear). */
    float[] terrainTop
) {
    /** Upper bound on paths read from one packet. Must be at least the largest salvo (30); a smaller cap misparses the rest of the packet. */
    public static final int MAX_PATHS = 150;

    public static final ProbeResults EMPTY = new ProbeResults(false, 0, 0, 0, 0, 0, 1, List.of(), 4, new float[0]);

    /** band: 0 Near .. 4 Extended, -1 for a probe from the legacy fan. */
    public record ProbePath(int id, int salvoId, ProbeFlight.Status status, float launchElevationDegrees, int band, float[] dist, float[] rel) {}

    public void write(PacketByteBuf buf) {
        buf.writeBoolean(present);
        if (!present) return;
        buf.writeVarInt(salvoId);
        buf.writeFloat(originX);
        buf.writeFloat(originY);
        buf.writeFloat(originZ);
        buf.writeFloat(headingX);
        buf.writeFloat(headingZ);
        buf.writeVarInt(probes.size());
        for (ProbePath path : probes) {
            buf.writeVarInt(path.id());
            buf.writeVarInt(path.salvoId());
            buf.writeEnumConstant(path.status());
            buf.writeFloat(path.launchElevationDegrees());
            buf.writeVarInt(path.band() + 1);
            buf.writeVarInt(path.dist().length);
            for (int i = 0; i < path.dist().length; i++) {
                buf.writeFloat(path.dist()[i]);
                buf.writeFloat(path.rel()[i]);
            }
        }
        buf.writeVarInt(terrainBinBlocks);
        buf.writeVarInt(terrainTop.length);
        for (float value : terrainTop) buf.writeFloat(value);
    }

    public static ProbeResults read(PacketByteBuf buf) {
        if (!buf.readBoolean()) return EMPTY;
        int salvoId = buf.readVarInt();
        float originX = buf.readFloat();
        float originY = buf.readFloat();
        float originZ = buf.readFloat();
        float headingX = buf.readFloat();
        float headingZ = buf.readFloat();
        int count = Math.min(buf.readVarInt(), MAX_PATHS);
        List<ProbePath> probes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int id = buf.readVarInt();
            int pathSalvo = buf.readVarInt();
            ProbeFlight.Status status = buf.readEnumConstant(ProbeFlight.Status.class);
            float elevation = buf.readFloat();
            int band = buf.readVarInt() - 1;
            int points = Math.min(buf.readVarInt(), 512);
            float[] dist = new float[points];
            float[] rel = new float[points];
            for (int p = 0; p < points; p++) {
                dist[p] = buf.readFloat();
                rel[p] = buf.readFloat();
            }
            probes.add(new ProbePath(id, pathSalvo, status, elevation, band, dist, rel));
        }
        int bin = Math.max(1, buf.readVarInt());
        int bins = Math.min(buf.readVarInt(), 1024);
        float[] terrain = new float[bins];
        for (int i = 0; i < bins; i++) terrain[i] = buf.readFloat();
        return new ProbeResults(true, salvoId, originX, originY, originZ, headingX, headingZ, probes, bin, terrain);
    }
}
