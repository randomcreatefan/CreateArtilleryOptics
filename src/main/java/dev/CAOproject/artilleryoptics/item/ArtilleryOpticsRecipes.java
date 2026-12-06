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
