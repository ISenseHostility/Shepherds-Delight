package tech.jarno.shepherdsdelight.client;

import java.util.Collection;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** The weathering recipes the server told this client about, for JEI. Minecraft itself no longer sends recipes to clients. */
public final class ClientRecipes {
    private static volatile List<WeatheringRecipe> recipes = List.of();

    private ClientRecipes() {
    }

    public static List<WeatheringRecipe> get() {
        return recipes;
    }

    public static void set(Collection<RecipeHolder<WeatheringRecipe>> received) {
        recipes = received.stream().map(RecipeHolder::value).toList();
    }
}
