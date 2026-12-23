// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import dev.CAOproject.artilleryoptics.coordinator.CannonState;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.CoordinatorRegistry;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import dev.CAOproject.artilleryoptics.identity.LinkState;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityService;
import dev.CAOproject.artilleryoptics.identity.mc.CannonIdentityStore;
import dev.CAOproject.artilleryoptics.integration.cbc.CbcBridge;
import dev.CAOproject.artilleryoptics.sight.SightLink;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import rbasamoyai.createbigcannons.cannon_control.cannon_mount.CannonMountBlockEntity;

/**
 * Server side of the Coordinator (M6). The rules live in the unit-tested {@link CoordinatorRegistry}; this class connects
 * them to the world: issuing and claiming item ids, registering a linked Designator's cannon, and verifying the state of
 * registered cannons without loading chunks. NOT compiled or tested through Loom yet.
 */
public final class CoordinatorService {
    private CoordinatorService() {}

    /** A registration together with the state verified right now; {@code stale} is true when the cannon is not loaded and only the last known state is shown. */
    public record View(int index, Registration registration, CannonState state, boolean stale) {}

    public record Resolved(Coordinator coordinator, String note) {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> CoordinatorCommand.register(dispatcher));
        CoordinatorMapService.register();
        RotationService.register();
        RemoteFire.register();
        VolleyService.register();
        dev.CAOproject.artilleryoptics.history.mc.SiteSurveyService.register();
        RadarIntelService.register();
    }

    public static boolean operator(ServerPlayerEntity player) {
        return player.hasPermissionLevel(2);
    }

    /** Finds the Coordinator an item stands for: issues an id to a new item, accepts the authoritative stack, and reissues a copy as a new empty Coordinator. */
    public static Resolved resolve(ServerPlayerEntity player, ItemStack stack) {
        CoordinatorStore store = CoordinatorStore.get(player.getServer());
        CoordinatorRegistry registry = store.registry();
        String id = CoordinatorStack.id(stack);
        String note = null;
        if (id != null) {
            CoordinatorRegistry.Claim claim = registry.claim(id, CoordinatorStack.token(stack));
            if (claim.kind() == CoordinatorRegistry.ClaimKind.AUTHORITATIVE) {
                CoordinatorStack.setToken(stack, claim.nextToken());
                store.markDirty();
                return new Resolved(registry.get(id), null);
            }
            note = claim.kind() == CoordinatorRegistry.ClaimKind.STALE_COPY
                ? "This Coordinator is a copy of " + id + ": reissued as a new, empty Coordinator."
                : "This Coordinator's id (" + id + ") is not known in this world: reissued as a new, empty Coordinator.";
            ArtilleryOptics.LOGGER.info("[coordinator] {} used by {}: {}", id, player.getName().getString(), claim.kind());
        }
        Coordinator issued = registry.create(player.getUuid());
        CoordinatorStack.set(stack, issued.id(), issued.token());
        store.markDirty();
        return new Resolved(issued, note);
    }

    /** Registers the cannon the Designator is linked to. Returns the message for the player. */
    public static String add(ServerPlayerEntity player, Coordinator coordinator, ItemStack designator) {
        MinecraftServer server = player.getServer();
        CoordinatorStore store = CoordinatorStore.get(server);
        if (!store.registry().canUse(coordinator.id(), player.getUuid(), operator(player))) return "You are not authorized on " + coordinator.id() + ".";
        SightLink.Target target = SightLink.read(designator);
        if (target == null) return "That Designator is not linked to a cannon.";
        ServerWorld world = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, target.dimension()));
        if (world == null || !world.isChunkLoaded(target.pos().getX() >> 4, target.pos().getZ() >> 4)) {
            return "The Designator's cannon is not loaded; its state cannot be verified.";
        }
        if (!(world.getBlockEntity(target.pos()) instanceof CannonMountBlockEntity mount)) return "The linked cannon mount no longer exists.";
        CannonIdentity current = CannonIdentityService.observe(world, mount);
        LinkState link = LinkState.of(SightLink.readGeneration(designator), current == null ? 0 : current.generation());
        switch (link) {
            case NO_CANNON: return "No assembled big cannon on the linked mount yet.";
            case UNKNOWN_LINK: return "This link predates cannon identities: link the Designator to the mount again.";
            case STALE: return "The cannon was disassembled since this Designator was linked: link it again.";
            default: break;
        }
        CoordinatorRegistry.AddResult result = store.registry().add(coordinator.id(), current, true, server.getOverworld().getTime());
        store.markDirty();
        ArtilleryOptics.LOGGER.info("[coordinator] {} add {}: {}", coordinator.id(), current.format(), result);
        return switch (result) {
            case ADDED -> "Registered " + current.format() + " with " + coordinator.id() + ".";
            case REPLACED_OLDER -> "Registered " + current.format() + " (replaced the older generation listed for that mount).";
            case STALE_GENERATION -> "A newer generation of that cannon is already registered.";
            case DUPLICATE -> current.format() + " is already registered with " + coordinator.id() + ".";
            default -> "Could not register: " + result + ".";
        };
    }

    /** Verifies every registration of a Coordinator. Loaded cannons are re-read and recorded; unloaded ones keep their last known state, flagged stale. */
    public static List<View> views(MinecraftServer server, Coordinator coordinator) {
        CoordinatorStore store = CoordinatorStore.get(server);
        CannonIdentityStore identities = CannonIdentityStore.get(server);
        long now = server.getOverworld().getTime();
        List<View> views = new ArrayList<>();
        List<Registration> registrations = List.copyOf(coordinator.registrations());
        for (int i = 0; i < registrations.size(); i++) {
            Registration reg = registrations.get(i);
            CannonIdentity cannon = reg.cannon();
            boolean valid = identities.registry().isValid(cannon);
            Identifier dimension = Identifier.tryParse(cannon.dimension());
            ServerWorld world = dimension == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dimension));
            boolean loaded = world != null && world.isChunkLoaded(cannon.x() >> 4, cannon.z() >> 4);
            boolean ready = false;
            if (valid && loaded && world.getBlockEntity(new BlockPos(cannon.x(), cannon.y(), cannon.z())) instanceof CannonMountBlockEntity mount) {
                ready = CbcBridge.reference(world, mount).isOk(); // reference load (4 charges), so an empty cannon is still ready for planning
            }
            CannonState state = CannonState.of(valid, loaded, ready);
            if (state == CannonState.UNAVAILABLE) {
                views.add(new View(i, reg, reg.lastKnown(), true)); // last known, shown as stale; never overwritten by "unavailable"
            } else {
                store.registry().record(coordinator.id(), i, state, now);
                views.add(new View(i, coordinator.registrations().get(i), state, false));
            }
        }
        store.markDirty();
        return views;
    }
}
