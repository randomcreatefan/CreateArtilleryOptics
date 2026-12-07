// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.designator.mc;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.ProbeMagazine;
import dev.CAOproject.artilleryoptics.designator.TierCosts;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

/** Reads and writes a Designator's permanent tier, stored in the item's NBT. */
public final class DesignatorStack {
    private static final String KEY_TIER = "Tier";
    private static final String KEY_MODEL = "CustomModelData";
    /** Model variant of the Heaven's Fury sprite, selected by the item model's custom_model_data override. */
    public static final int HEAVENS_FURY_MODEL = 1;

    private DesignatorStack() {}

    public static DesignatorTier tier(ItemStack stack) {
        NbtCompound nbt = stack.getNbt();
        int ordinal = nbt == null ? 0 : nbt.getInt(KEY_TIER);
        DesignatorTier[] tiers = DesignatorTier.values();
        return tiers[Math.max(0, Math.min(ordinal, tiers.length - 1))];
    }

    public static void setTier(ItemStack stack, DesignatorTier tier) {
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putInt(KEY_TIER, tier.ordinal());
        if (tier == DesignatorTier.MK_VI) nbt.putInt(KEY_MODEL, HEAVENS_FURY_MODEL);
        else nbt.remove(KEY_MODEL);
    }
}
