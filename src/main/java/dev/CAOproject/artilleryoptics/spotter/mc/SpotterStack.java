// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.spotter.mc;

import java.util.UUID;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/**
 * The Spotter's identity on its item. The binding to a Coordinator lives in the Coordinator registry, not on the item, so an NBT copy
 * of a Spotter is simply the same Spotter (same id, same binding, shared cooldown).
 */
public final class SpotterStack {
    private static final String KEY_ID = "SpotterId";

    private SpotterStack() {}

    public static String id(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null || !nbt.contains(KEY_ID) ? null : nbt.getString(KEY_ID);
    }

    /** The Spotter's id, issuing one the first time it is needed. */
    public static String idOrIssue(ItemStack stack) {
        String id = id(stack);
        if (id != null) return id;
        id = UUID.randomUUID().toString().substring(0, 8);
        stack.getOrCreateNbt().putString(KEY_ID, id);
        return id;
    }
}
