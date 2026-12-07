// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.recon.mc;

import java.util.HashMap;
import java.util.Map;

import dev.CAOproject.artilleryoptics.recon.BlockCell;
import dev.CAOproject.artilleryoptics.recon.WorldView;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesHandler;
import rbasamoyai.createbigcannons.block_armor_properties.BlockArmorPropertiesProvider;

/**
 * Minecraft-facing implementation of {@link WorldView}. NOT compiled or tested through Loom yet.
 *
 * Read-only and never loads chunks: a position in an unloaded chunk or outside the height limit is UNKNOWN.
 * "Solid" means a non-empty collision shape; empty-collision blocks (air, plants, water) are OPEN. The four property
 * values are vanilla hardness, vanilla blast resistance, and CBC's block_armor toughness and hardness (read through the
 * same provider the projectile uses, with the same final argument).
 */
public final class McWorldView implements WorldView {
    private final ServerWorld world;
    private final Map<Long, Boolean> chunkLoaded = new HashMap<>();

    public McWorldView(ServerWorld world) {
        this.world = world;
    }

    @Override
    public BlockCell cellAt(int x, int y, int z) {
        if (world.isOutOfHeightLimit(y)) return BlockCell.UNKNOWN;
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        boolean loaded = chunkLoaded.computeIfAbsent(ChunkPos.toLong(chunkX, chunkZ),
            key -> world.getChunkManager().isChunkLoaded(chunkX, chunkZ));
        if (!loaded) return BlockCell.UNKNOWN;

        BlockPos pos = new BlockPos(x, y, z);
        BlockState state = world.getBlockState(pos);
        if (state.getCollisionShape(world, pos).isEmpty()) return BlockCell.OPEN;

        double toughness = Double.NaN;
        double cbcHardness = Double.NaN;
        try {
            BlockArmorPropertiesProvider armor = BlockArmorPropertiesHandler.getProperties(state);
            toughness = armor.toughness(world, state, pos, true);
            cbcHardness = armor.hardness(world, state, pos, true);
        } catch (RuntimeException e) {
            // CBC could not describe this block; leave both values unknown instead of reporting zero.
        }
        return BlockCell.solid(Registries.BLOCK.getId(state.getBlock()).toString(),
            state.getHardness(world, pos), state.getBlock().getBlastResistance(), toughness, cbcHardness);
    }
}
