// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.coordinator.mc;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** The Coordinator id and sequence token carried by the item. The registry, not the item, is authoritative. */
public final class CoordinatorStack {
    private static final String KEY_ID = "CoordinatorId";
    private static final String KEY_TOKEN = "CoordinatorToken";

    private CoordinatorStack() {}

    /** The id on the stack, or null when this Coordinator has not been issued one yet. */
    public static String id(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null || !nbt.contains(KEY_ID) ? null : nbt.getString(KEY_ID);
    }

    public static long token(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? 0L : nbt.getLong(KEY_TOKEN);
    }

    public static void set(ItemStack stack, String id, long token) {
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString(KEY_ID, id);
        nbt.putLong(KEY_TOKEN, token);
    }

    public static void setToken(ItemStack stack, long token) {
        stack.getOrCreateNbt().putLong(KEY_TOKEN, token);
    }
}
