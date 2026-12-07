// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator.mc;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.ProbeMagazine;
import dev.CAOproject.artilleryoptics.designator.TierCosts;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/**
 * Per-player probe magazines, saved with the world so they survive restarts. All values are server-side; time is the
 * overworld's world time (not affected by sleeping or /time set), and recharge is settled lazily from timestamps.
 */
public final class MagazineStore extends PersistentState {
    private static final String ID = "artillery_optics_magazines";

    private final Map<UUID, ProbeMagazine> magazines = new HashMap<>();

    public static MagazineStore get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
            .getOrCreate(MagazineStore::fromNbt, MagazineStore::new, ID);
    }

    /** The player's magazine, created full at the given capacity the first time it is needed. */
    public ProbeMagazine magazine(UUID player, int capacityIfNew, long nowTick) {
        return magazines.computeIfAbsent(player, id -> {
            markDirty();
            return ProbeMagazine.full(capacityIfNew, nowTick);
        });
    }

    public static MagazineStore fromNbt(NbtCompound root) {
        MagazineStore store = new MagazineStore();
        NbtList list = root.getList("Magazines", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            if (!entry.contains("Player")) continue;
            UUID player = NbtHelper.toUuid(entry.get("Player"));
            store.magazines.put(player, new ProbeMagazine(entry.getInt("Capacity"), entry.getInt("Probes"),
                entry.getLong("Progress"), entry.getLong("LastTick")));
        }
        return store;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound root) {
        NbtList list = new NbtList();
        magazines.forEach((player, magazine) -> {
            NbtCompound entry = new NbtCompound();
            entry.put("Player", NbtHelper.fromUuid(player));
            entry.putInt("Capacity", magazine.capacity());
            entry.putInt("Probes", magazine.probes());
            entry.putLong("Progress", magazine.progressUnits());
            entry.putLong("LastTick", magazine.lastTick());
            list.add(entry);
        });
        root.put("Magazines", list);
        return root;
    }
}
