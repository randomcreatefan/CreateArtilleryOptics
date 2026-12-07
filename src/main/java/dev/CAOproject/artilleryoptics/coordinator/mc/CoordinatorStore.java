// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import java.util.UUID;

import dev.CAOproject.artilleryoptics.coordinator.CannonState;
import dev.CAOproject.artilleryoptics.coordinator.Coordinator;
import dev.CAOproject.artilleryoptics.coordinator.CoordinatorRegistry;
import dev.CAOproject.artilleryoptics.coordinator.Registration;
import dev.CAOproject.artilleryoptics.identity.CannonIdentity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Coordinators, their registrations and authorization lists, saved with the world. NOT compiled or tested through Loom yet. */
public final class CoordinatorStore extends PersistentState {
    private static final String ID = "artillery_optics_coordinators";

    private final CoordinatorRegistry registry = new CoordinatorRegistry();

    public static CoordinatorStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(CoordinatorStore::fromNbt, CoordinatorStore::new, ID);
    }

    public CoordinatorRegistry registry() { return registry; }

    public static CoordinatorStore fromNbt(NbtCompound root) {
        CoordinatorStore store = new CoordinatorStore();
        NbtList list = root.getList("Coordinators", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound c = list.getCompound(i);
            if (!c.contains("Owner")) continue;
            Coordinator coordinator = store.registry.restore(c.getString("Id"), NbtHelper.toUuid(c.get("Owner")), c.getLong("Token"));
            NbtList auth = c.getList("Authorized", NbtElement.INT_ARRAY_TYPE);
            for (int a = 0; a < auth.size(); a++) coordinator.authorized().add(NbtHelper.toUuid(auth.get(a)));
            NbtList spotters = c.getList("Spotters", NbtElement.STRING_TYPE);
            for (int s = 0; s < spotters.size(); s++) coordinator.spotters().add(spotters.getString(s));
            NbtList regs = c.getList("Registrations", NbtElement.COMPOUND_TYPE);
            CannonState[] states = CannonState.values();
            for (int r = 0; r < regs.size(); r++) {
                NbtCompound e = regs.getCompound(r);
                CannonIdentity cannon = new CannonIdentity(e.getString("Dimension"), e.getInt("X"), e.getInt("Y"), e.getInt("Z"), e.getInt("Generation"));
                int state = Math.max(0, Math.min(e.getInt("State"), states.length - 1));
                coordinator.registrations().add(new Registration(cannon, e.getLong("Added"), states[state], e.getLong("Verified")));
            }
        }
        return store;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound root) {
        NbtList list = new NbtList();
        for (Coordinator coordinator : registry.all()) {
            NbtCompound c = new NbtCompound();
            c.putString("Id", coordinator.id());
            c.put("Owner", NbtHelper.fromUuid(coordinator.owner()));
            c.putLong("Token", coordinator.token());
            NbtList auth = new NbtList();
            for (UUID uuid : coordinator.authorized()) auth.add(NbtHelper.fromUuid(uuid));
            c.put("Authorized", auth);
            NbtList spotters = new NbtList();
            for (String spotter : coordinator.spotters()) spotters.add(NbtString.of(spotter));
            c.put("Spotters", spotters);
            NbtList regs = new NbtList();
            for (Registration reg : coordinator.registrations()) {
                NbtCompound e = new NbtCompound();
                e.putString("Dimension", reg.cannon().dimension());
                e.putInt("X", reg.cannon().x());
                e.putInt("Y", reg.cannon().y());
                e.putInt("Z", reg.cannon().z());
                e.putInt("Generation", reg.cannon().generation());
                e.putLong("Added", reg.addedTick());
                e.putInt("State", reg.lastKnown().ordinal());
                e.putLong("Verified", reg.lastKnownTick());
                regs.add(e);
            }
            c.put("Registrations", regs);
            list.add(c);
        }
        root.put("Coordinators", list);
        return root;
    }
}
