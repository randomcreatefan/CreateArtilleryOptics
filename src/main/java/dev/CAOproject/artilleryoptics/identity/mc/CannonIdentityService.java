// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity.mc;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.CannonIdentityRegistry;
import dev.CAOproject.artilleryoptics.identity.IdentityTracker;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Server side of cannon identity (M5). Cannon mounts that load are tracked; once a second every tracked mount is checked,
 * and an assembled big cannon gets an identity (generation 1 the first time, the next generation after every disassembly).
 * Rotating (yaw and pitch) never changes it. A disassembly needs positive evidence ({@link CbcBridge.Assembly#ABSENT}: the mount
 * reports it is not running, a different contraption, or the mount block is gone) on {@link IdentityTracker#MISSES_REQUIRED}
 * consecutive checks. A mount whose contraption entity is merely not available (far from the player, entity not loaded) is
 * UNRESOLVED: no miss, no new generation, so links survive the cannon being out of range. A cannon whose mount block was removed is detected from the saved identities once its chunk is loaded.
 * Nothing here loads chunks. NOT compiled or tested through Loom yet; the rules (registry, tracker, link state) are unit-tested.
 */
public final class CannonIdentityService {
    private static final int POLL_INTERVAL_TICKS = 20;
    private static final Map<ServerWorld, Set<BlockPos>> TRACKED = new WeakHashMap<>();

    private CannonIdentityService() {}

    public static void register() {
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, world) -> {
            if (blockEntity instanceof CannonMountBlockEntity) {
                TRACKED.computeIfAbsent(world, w -> new HashSet<>()).add(blockEntity.getPos().toImmutable());
            }
        });
        ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, world) -> {
            Set<BlockPos> tracked = TRACKED.get(world);
            if (tracked != null) tracked.remove(blockEntity.getPos());
        });
        ServerTickEvents.END_SERVER_TICK.register(CannonIdentityService::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            CannonIdentityCommand.register(dispatcher));
    }

    public static String dimensionOf(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    /** Looks at one mount now, updates the saved identities, and returns the identity of its assembled cannon or null. */
    public static CannonIdentity observe(ServerWorld world, CannonMountBlockEntity mount) {
        CannonIdentityStore store = CannonIdentityStore.get(world.getServer());
        TRACKED.computeIfAbsent(world, w -> new HashSet<>()).add(mount.getPos().toImmutable());
        update(store, dimensionOf(world), mount.getPos(), CbcBridge.assembly(mount));
        BlockPos p = mount.getPos();
        return store.registry().current(dimensionOf(world), p.getX(), p.getY(), p.getZ());
    }

    /** The identity of the cannon last seen assembled at this mount (null when none is), without looking at the world. */
    public static CannonIdentity currentIdentity(ServerWorld world, BlockPos pos) {
        return CannonIdentityStore.get(world.getServer()).registry().current(dimensionOf(world), pos.getX(), pos.getY(), pos.getZ());
    }

    /** Every identity entry, assembled or not. */
    public static List<CannonIdentityRegistry.Entry> all(MinecraftServer server) {
        return CannonIdentityStore.get(server).registry().entries();
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % POLL_INTERVAL_TICKS != 0) return;
        CannonIdentityStore store = CannonIdentityStore.get(server);
        for (ServerWorld world : server.getWorlds()) {
            String dimension = dimensionOf(world);
            Set<BlockPos> tracked = TRACKED.get(world);
            if (tracked != null) {
                for (BlockPos pos : List.copyOf(tracked)) {
                    if (!(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
                        tracked.remove(pos);
                        continue;
                    }
                    update(store, dimension, pos, CbcBridge.assembly(mount));
                }
            }
            // A cannon whose mount block is gone is no longer tracked: find it from the saved identities (loaded chunks only).
            // A mount that is still there was already checked above, so only a missing mount block is evidence here.
            for (CannonIdentityRegistry.Entry entry : store.tracker().assembledEntries()) {
                if (!entry.dimension().equals(dimension)) continue;
                BlockPos pos = new BlockPos(entry.x(), entry.y(), entry.z());
                if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;
                if (!(world.getBlockEntity(pos) instanceof CannonMountBlockEntity)) {
                    update(store, dimension, pos, CbcBridge.Assembly.ABSENT);
                }
            }
        }
    }

    private static void update(CannonIdentityStore store, String dimension, BlockPos pos, CbcBridge.Assembly assembly) {
        IdentityTracker tracker = store.tracker();
        IdentityTracker.Change change = switch (assembly) {
            case ASSEMBLED -> tracker.report(dimension, pos.getX(), pos.getY(), pos.getZ(), true);
            case ABSENT -> tracker.report(dimension, pos.getX(), pos.getY(), pos.getZ(), false);
            case UNRESOLVED_RUNNING -> tracker.reportUnresolved(dimension, pos.getX(), pos.getY(), pos.getZ(), true);
            case UNRESOLVED_UNKNOWN -> tracker.reportUnresolved(dimension, pos.getX(), pos.getY(), pos.getZ(), false);
        };
        switch (change.kind()) {
            case ASSEMBLED -> {
                store.markDirty();
                ArtilleryOptics.LOGGER.info("[identity] cannon assembled: {}", change.identity().format());
            }
            case DISASSEMBLED -> {
                store.markDirty();
                ArtilleryOptics.LOGGER.info("[identity] cannon disassembled, identity invalid: {}", change.identity().format());
            }
            default -> { }
        }
    }
}
