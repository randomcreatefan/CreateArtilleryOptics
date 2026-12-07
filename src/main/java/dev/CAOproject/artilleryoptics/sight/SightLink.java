// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.sight;

import dev.CAOproject.artilleryoptics.item.SightItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/** The cannon mount a sight item is linked to, stored in the item's NBT. Shared by client and server. */
public final class SightLink {
    private static final String KEY_DIMENSION = "LinkedDimension";
    private static final String KEY_POS = "LinkedPos";
    private static final String KEY_GENERATION = "LinkedGeneration";

    private SightLink() {}

    public record Target(Identifier dimension, BlockPos pos) {}

    public static Target read(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        if (nbt == null || !nbt.contains(KEY_DIMENSION) || !nbt.contains(KEY_POS)) return null;
        Identifier dimension = Identifier.tryParse(nbt.getString(KEY_DIMENSION));
        if (dimension == null) return null;
        return new Target(dimension, BlockPos.fromLong(nbt.getLong(KEY_POS)));
    }

    public static void write(ItemStack stack, Identifier dimension, BlockPos pos) {
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString(KEY_DIMENSION, dimension.toString());
        nbt.putLong(KEY_POS, pos.asLong());
    }

    /** The cannon generation recorded when the link was made, or 0 when none (a link made before identities existed). */
    public static int readGeneration(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        return nbt == null ? 0 : nbt.getInt(KEY_GENERATION);
    }

    public static void writeGeneration(ItemStack stack, int generation) {
        stack.getOrCreateNbt().putInt(KEY_GENERATION, generation);
    }

    /** The sight item the player is holding (main hand first), or null. */
    public static ItemStack held(PlayerEntity player) {
        ItemStack main = player.getStackInHand(Hand.MAIN_HAND);
        if (main.getItem() instanceof SightItem) return main;
        ItemStack off = player.getStackInHand(Hand.OFF_HAND);
        return off.getItem() instanceof SightItem ? off : null;
    }
}
