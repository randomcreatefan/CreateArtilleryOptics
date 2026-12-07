// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration;

import java.util.function.ToDoubleFunction;

import dev.CAOproject.artilleryoptics.sim.ProbeWorld;
import dev.CAOproject.artilleryoptics.sim.Vec3d;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;

/**
 * Read-only Minecraft world adapter. It checks every crossed chunk before raycasting so
 * the probe system never asks Minecraft to load terrain on its behalf.
 */
public final class MinecraftProbeWorld implements ProbeWorld {
    private final ServerWorld world;
    private final ToDoubleFunction<BlockPos> fluidDragLookup;

    public MinecraftProbeWorld(ServerWorld world, ToDoubleFunction<BlockPos> fluidDragLookup) {
        this.world = world;
        this.fluidDragLookup = fluidDragLookup;
    }

    @Override
    public boolean isLoaded(Vec3d position) {
        BlockPos blockPos = BlockPos.ofFloored(position.x(), position.y(), position.z());
        return world.isChunkLoaded(blockPos.getX() >> 4, blockPos.getZ() >> 4);
    }

    @Override
    public TraceResult traceBlocks(Vec3d start, Vec3d end) {
        if (!allChunksAlongSegmentLoaded(start, end)) return TraceResult.unloaded();

        BlockHitResult hit = world.raycast(new RaycastContext(
            toMinecraft(start), toMinecraft(end),
            RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE,
            null
        ));
        if (hit.getType() == HitResult.Type.MISS) return TraceResult.miss();

        String blockId = Registries.BLOCK.getId(world.getBlockState(hit.getBlockPos()).getBlock()).toString();
        return TraceResult.hit(fromMinecraft(hit.getPos()), blockId);
    }

    @Override
    public double fluidDragAt(Vec3d position) {
        BlockPos blockPos = BlockPos.ofFloored(position.x(), position.y(), position.z());
        return Math.max(0.0, fluidDragLookup.applyAsDouble(blockPos));
    }

    private boolean allChunksAlongSegmentLoaded(Vec3d start, Vec3d end) {
        // Check the entire X/Z chunk bounding rectangle, not just sampled points. This is
        // deliberately conservative: it can reject a ray near an unloaded neighbouring
        // chunk, but it cannot miss a narrow chunk crossing and accidentally trigger a load.
        int minChunkX = ((int) Math.floor(Math.min(start.x(), end.x()))) >> 4;
        int maxChunkX = ((int) Math.floor(Math.max(start.x(), end.x()))) >> 4;
        int minChunkZ = ((int) Math.floor(Math.min(start.z(), end.z()))) >> 4;
        int maxChunkZ = ((int) Math.floor(Math.max(start.z(), end.z()))) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.isChunkLoaded(chunkX, chunkZ)) return false;
            }
        }
        return true;
    }

    private static net.minecraft.util.math.Vec3d toMinecraft(Vec3d value) {
        return new net.minecraft.util.math.Vec3d(value.x(), value.y(), value.z());
    }

    private static Vec3d fromMinecraft(net.minecraft.util.math.Vec3d value) {
        return new Vec3d(value.x, value.y, value.z);
    }
}
