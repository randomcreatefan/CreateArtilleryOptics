// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import dev.CAOproject.artilleryoptics.designator.DesignatorTier;
import dev.CAOproject.artilleryoptics.designator.mc.DesignatorStack;
import net.minecraft.inventory.RecipeInputInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Heaven's Fury (Designator Mk VI): one fully upgraded Mk V Designator plus one Ascension Core, shapeless (the approved
 * route; the Ascension Core itself is made by Mechanical Crafting, a recipe that is not decided yet). A custom recipe because
 * vanilla recipes cannot require an item's NBT (the tier). The result is a copy of the Designator with only its tier changed,
 * so its cannon link and any other stack data are kept; the magazine and recharge progress belong to the player, not the
 * stack. An incomplete Mk V (any lower tier) never matches, so nothing is consumed for it.
 */
public final class HeavensFuryRecipe extends SpecialCraftingRecipe {
    public HeavensFuryRecipe(Identifier id, CraftingRecipeCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(RecipeInputInventory inventory, World world) {
        int designators = 0;
        int cores = 0;
        int others = 0;
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof SightItem && DesignatorStack.tier(stack) == DesignatorTier.MK_V) designators++;
            else if (stack.isOf(ArtilleryOpticsItems.ASCENSION_CORE)) cores++;
            else others++;
        }
        return designators == 1 && cores == 1 && others == 0;
    }

    @Override
    public ItemStack craft(RecipeInputInventory inventory, DynamicRegistryManager registryManager) {
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.getItem() instanceof SightItem) {
                ItemStack result = stack.copy();
                result.setCount(1);
                DesignatorStack.setTier(result, DesignatorTier.MK_VI);
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean fits(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ArtilleryOpticsRecipes.HEAVENS_FURY;
    }
}
