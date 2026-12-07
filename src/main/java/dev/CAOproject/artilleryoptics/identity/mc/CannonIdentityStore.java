// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.identity.mc;

import java.util.ArrayList;
import java.util.List;

import dev.CAOproject.artilleryoptics.identity.CannonIdentityRegistry;
import dev.CAOproject.artilleryoptics.identity.IdentityTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Cannon identities (dimension, mount position, generation, assembled), saved with the world. NOT compiled or tested through Loom yet. */
public final class CannonIdentityStore extends PersistentState {
    private static final String ID = "artillery_optics_cannon_identities";

    private final CannonIdentityRegistry registry = new CannonIdentityRegistry();
    /** Debounce state is not saved: a fresh session starts with no pending misses. */
    private final IdentityTracker tracker = new IdentityTracker(registry);

    public static CannonIdentityStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
            .getOrCreate(CannonIdentityStore::fromNbt, CannonIdentityStore::new, ID);
    }

    public CannonIdentityRegistry registry() { return registry; }

    public IdentityTracker tracker() { return tracker; }

    public static CannonIdentityStore fromNbt(NbtCompound root) {
        CannonIdentityStore store = new CannonIdentityStore();
        List<CannonIdentityRegistry.Entry> entries = new ArrayList<>();
        NbtList list = root.getList("Cannons", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound c = list.getCompound(i);
            entries.add(new CannonIdentityRegistry.Entry(c.getString("Dimension"), c.getInt("X"), c.getInt("Y"), c.getInt("Z"),
                c.getInt("Generation"), c.getBoolean("Assembled")));
        }
        store.registry.restore(entries);
        return store;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound root) {
        NbtList list = new NbtList();
        for (CannonIdentityRegistry.Entry e : registry.entries()) {
            NbtCompound c = new NbtCompound();
            c.putString("Dimension", e.dimension());
            c.putInt("X", e.x());
            c.putInt("Y", e.y());
            c.putInt("Z", e.z());
            c.putInt("Generation", e.generation());
            c.putBoolean("Assembled", e.assembled());
            list.add(c);
        }
        root.put("Cannons", list);
        return root;
    }
}
