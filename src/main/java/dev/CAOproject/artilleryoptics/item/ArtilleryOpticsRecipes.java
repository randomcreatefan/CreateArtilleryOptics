// Artillery Optics: hobby Minecraft 1.20.1 (Fabric) mod, addon for Create Big Cannons.
// Cannons, targets, probes and firing solutions here are in-game blocks, entities and coordinates only.
package dev.CAOproject.artilleryoptics.item;

import dev.CAOproject.artilleryoptics.ArtilleryOptics;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialRecipeSerializer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ArtilleryOpticsRecipes {
    public static RecipeSerializer<HeavensFuryRecipe> HEAVENS_FURY;

    private ArtilleryOpticsRecipes() {}

    public static void register() {
        HEAVENS_FURY = Registry.register(Registries.RECIPE_SERIALIZER, new Identifier(ArtilleryOptics.MOD_ID, "heavens_fury"),
            new SpecialRecipeSerializer<>(HeavensFuryRecipe::new));
    }
}
