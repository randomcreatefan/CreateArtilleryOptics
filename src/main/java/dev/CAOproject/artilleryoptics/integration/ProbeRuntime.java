// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.integration;

import java.util.Map;
import java.util.WeakHashMap;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.sim.ProbeInput;
import dev.CAOproject.artilleryoptics.sim.ProbeSalvoManager;
import dev.CAOproject.artilleryoptics.sim.ProbeSettings;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Server-side owner for temporary probe simulations. No probe is ever registered as an Entity. */
public final class ProbeRuntime {
    private static final Map<ServerWorld, ProbeSalvoManager> MANAGERS = new WeakHashMap<>();
    @FunctionalInterface
    public interface FluidDragLookup {
        double get(ServerWorld world, BlockPos position);
    }

    private static FluidDragLookup fluidDragLookup = CbcBridge::fluidDrag;
    private static boolean registered;

    private ProbeRuntime() {}

    public static void register() {
        if (registered) return;
        registered = true;
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            ProbeSalvoManager manager = MANAGERS.get(world);
            if (manager == null) return;
            manager.tick(new MinecraftProbeWorld(world, position -> fluidDragLookup.get(world, position)), world.getTime());
        });
    }

    /** Overrides the fluid drag lookup (tests only). The default is CBC's own FluidDragHandler. */
    public static void setFluidDragLookup(FluidDragLookup lookup) {
        fluidDragLookup = lookup == null ? CbcBridge::fluidDrag : lookup;
    }

    /** Called by a future validated server packet after it has captured a mounted-cannon snapshot. */
    public static ProbeSalvoManager.LaunchResult launch(ServerWorld world, ProbeInput input, int count) {
        return manager(world).launchSalvo(input, count, world.getTime());
    }

    public static ProbeSalvoManager manager(ServerWorld world) {
        return MANAGERS.computeIfAbsent(world, ignored -> {
            ProbeSalvoManager manager = new ProbeSalvoManager(ProbeSettings.defaults());
            manager.setEventLog(message -> ArtilleryOptics.LOGGER.info("[probes] {}", message));
            return manager;
        });
    }
}
