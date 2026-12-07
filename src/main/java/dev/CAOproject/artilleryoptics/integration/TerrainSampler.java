// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration;

import java.util.List;

import dev.CAOproject.artilleryoptics.bands.TerrainReference;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.Heightmap;

/**
 * Reads the ground height around a cannon for the band planner. Read-only and never loads chunks: a sample point in an
 * unloaded chunk is skipped. The sample points and the median come from the unit-tested {@link TerrainReference}.
 * NOT compiled or tested through Loom yet.
 */
public final class TerrainSampler {
    private TerrainSampler() {}

    /**
     * Median surface height on rings around the muzzle (the y of the top face of the ground, where a shell lands), or NaN
     * when no sample point is in a loaded chunk. Leaves are ignored; fluids count as surface.
     */
    public static double referenceGroundHeight(ServerWorld world, Vec3d muzzle) {
        List<double[]> offsets = TerrainReference.offsets();
        double[] heights = new double[offsets.size()];
        for (int i = 0; i < heights.length; i++) {
            int x = (int) Math.floor(muzzle.x() + offsets.get(i)[0]);
            int z = (int) Math.floor(muzzle.z() + offsets.get(i)[1]);
            heights[i] = world.isChunkLoaded(x >> 4, z >> 4)
                ? world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) : Double.NaN;
        }
        return TerrainReference.median(heights);
    }
}
