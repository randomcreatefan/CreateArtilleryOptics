// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlock;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Game mechanics only: fires a Create Big Cannons mount the same way a redstone pulse on its fire input does.
 * CBC 5.8.2 {@code CannonMountBlockEntity.onRedstoneUpdate(assemblyNow, assemblyPrev, fireNow, firePrev, signal)}: a change between
 * fireNow and firePrev is a fire edge, which CBC forwards to the contraption together with its own checks. Nothing is bypassed:
 * an unloaded, unassembled or not-running mount simply refuses here. The pulse is released a few ticks later, like a real signal.
 */
public final class RemoteFire {
    private static final int PULSE_TICKS = 4;
    private static final int SIGNAL = 15;

    private record Release(Identifier dimension, BlockPos pos, int[] ticksLeft) {}

    private static final List<Release> RELEASES = new ArrayList<>();

    private RemoteFire() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RemoteFire::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> RELEASES.clear());
    }

    /** Presses the fire input of this mount. Returns null when the pulse was sent, otherwise why not. */
    public static String press(ServerWorld world, CannonMountBlockEntity mount) {
        if (!CbcBridge.isAssembledBigCannon(mount) || !mount.isRunning()) return "That cannon is not assembled and running.";
        if (mount.getCachedState().get(CannonMountBlock.FIRE_POWERED)) return "That mount's fire input is already powered.";
        BlockPos pos = mount.getPos();
        // Assembly flags equal (running both times): CBC leaves assembly alone and only handles the fire edge.
        mount.onRedstoneUpdate(true, true, true, false, SIGNAL);
        RELEASES.add(new Release(world.getRegistryKey().getValue(), pos, new int[] {PULSE_TICKS}));
        return null;
    }

    /** Fires the registered cannon this identity names, where it points. Returns the message for the player (never null). */
    public static String pressIdentity(MinecraftServer server, dev.CAOproject.artilleryoptics.identity.CannonIdentity cannon) {
        Identifier dimension = Identifier.tryParse(cannon.dimension());
        ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
        BlockPos pos = new BlockPos(cannon.x(), cannon.y(), cannon.z());
        if (world == null || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
            || !(world.getBlockEntity(pos) instanceof CannonMountBlockEntity mount)) {
            return "The cannon is not loaded.";
        }
        String why = press(world, mount);
        return why == null ? cannon.format() + " fired." : "Not fired: " + why;
    }

    private static void tick(MinecraftServer server) {
        if (RELEASES.isEmpty()) return;
        for (Iterator<Release> it = RELEASES.iterator(); it.hasNext();) {
            Release r = it.next();
            if (--r.ticksLeft()[0] > 0) continue;
            ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, r.dimension()));
            if (world != null && !world.isChunkLoaded(r.pos().getX() >> 4, r.pos().getZ() >> 4)) continue; // retry once loaded
            it.remove();
            if (world == null) continue;
            if (world.getBlockEntity(r.pos()) instanceof CannonMountBlockEntity mount && mount.getCachedState().get(CannonMountBlock.FIRE_POWERED)) {
                mount.onRedstoneUpdate(mount.isRunning(), mount.isRunning(), false, true, 0);
            }
        }
    }
}
