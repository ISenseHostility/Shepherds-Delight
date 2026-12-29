package tech.jarno.shepherdsdelight.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.Weather;

/**
 * One item left out in one kind of weather becomes another item.
 *
 * @param time how many ticks of that weather it takes. Ignored for lightning, which is instant.
 */
public record WeatheringRecipe(ResourceLocation id, Weather weather, Ingredient ingredient, ItemStack result, int time) implements Recipe<WeatheringRecipe.Input> {
    public static final int DEFAULT_TIME = 1200;

    public static class Input extends SimpleContainer {
        private final Weather weather;

        public Input(ItemStack stack, Weather weather) {
            super(stack);
            this.weather = weather;
        }
    }

    public static Optional<WeatheringRecipe> find(Level level, ItemStack stack, Weather weather) {
        return stack.isEmpty() ? Optional.empty()
                : level.getRecipeManager().getRecipeFor(ModContent.WEATHERING.get(), new Input(stack, weather), level);
    }

    /** Whether any weather does something to this item. */
    public static boolean isIngredient(Level level, ItemStack stack) {
        return all(level).anyMatch(recipe -> recipe.ingredient().test(stack));
    }

    public static Stream<WeatheringRecipe> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModContent.WEATHERING.get()).stream();
    }

    @Override
    public boolean matches(Input input, Level level) {
        return input.weather == this.weather && this.ingredient.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(Input input, RegistryAccess registries) {
        return this.result.copy();
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, this.ingredient);
    }

    @Override
    public boolean isSpecial() {
        return true; // Keeps it out of the vanilla recipe book, which has no category for it.
    }

    @Override
    public RecipeSerializer<WeatheringRecipe> getSerializer() {
        return ModContent.WEATHERING_SERIALIZER.get();
    }

    @Override
    public RecipeType<WeatheringRecipe> getType() {
        return ModContent.WEATHERING.get();
    }

    public static class Serializer implements RecipeSerializer<WeatheringRecipe> {
        @Override
        public WeatheringRecipe fromJson(ResourceLocation id, JsonObject json) {
            String name = GsonHelper.getAsString(json, "weather");
            Weather weather = Weather.byName(name);
            if (weather == null) {
                throw new JsonParseException("Unknown weather " + name + ", expected sun, rain, snow or lightning");
            }
            Ingredient ingredient = Ingredient.fromJson(json.get("ingredient"), false);
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            int time = GsonHelper.getAsInt(json, "time", DEFAULT_TIME);
            if (time <= 0) {
                throw new JsonParseException("time must be more than 0, got " + time);
            }
            return new WeatheringRecipe(id, weather, ingredient, result, time);
        }

        @Override
        public WeatheringRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new WeatheringRecipe(id, buffer.readEnum(Weather.class), Ingredient.fromNetwork(buffer), buffer.readItem(), buffer.readVarInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, WeatheringRecipe recipe) {
            buffer.writeEnum(recipe.weather);
            recipe.ingredient.toNetwork(buffer);
            buffer.writeItem(recipe.result);
            buffer.writeVarInt(recipe.time);
        }
    }
}
