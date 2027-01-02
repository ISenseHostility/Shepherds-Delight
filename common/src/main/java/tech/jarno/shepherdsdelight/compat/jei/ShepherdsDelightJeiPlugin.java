package tech.jarno.shepherdsdelight.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** Only loaded when JEI is installed. */
@JeiPlugin
public class ShepherdsDelightJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ShepherdsDelight.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new WeatheringCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // Without a mod that adds tomatoes, nothing makes sun-dried ones.
        registration.addRecipes(WeatheringCategory.TYPE, WeatheringRecipe.all(Minecraft.getInstance().level).filter(recipe -> !recipe.ingredient().isEmpty()).toList());
        registration.addIngredientInfo(ModContent.WEATHERVANE_ITEM.get(), Component.translatable("jei.shepherdsdelight.weathervane"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModContent.WEATHER_RACK_ITEM.get(), WeatheringCategory.TYPE);
    }
}
