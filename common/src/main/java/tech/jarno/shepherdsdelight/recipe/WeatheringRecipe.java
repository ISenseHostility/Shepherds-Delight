package tech.jarno.shepherdsdelight.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.Weather;

/**
 * One item left out in one kind of weather becomes another item.
 *
 * @param time how many ticks of that weather it takes. Ignored for lightning, which is instant.
 */
public record WeatheringRecipe(Weather weather, Ingredient ingredient, ItemStack result, int time) implements Recipe<WeatheringRecipe.Input> {
    public static final int DEFAULT_TIME = 1200;

    public static final MapCodec<WeatheringRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Weather.CODEC.fieldOf("weather").forGetter(WeatheringRecipe::weather),
            Ingredient.CODEC.fieldOf("ingredient").forGetter(WeatheringRecipe::ingredient),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(WeatheringRecipe::result),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("time", DEFAULT_TIME).forGetter(WeatheringRecipe::time)
    ).apply(instance, WeatheringRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WeatheringRecipe> STREAM_CODEC = StreamCodec.composite(
            Weather.STREAM_CODEC, WeatheringRecipe::weather,
            Ingredient.CONTENTS_STREAM_CODEC, WeatheringRecipe::ingredient,
            ItemStack.STREAM_CODEC, WeatheringRecipe::result,
            ByteBufCodecs.VAR_INT, WeatheringRecipe::time,
            WeatheringRecipe::new);

    public record Input(ItemStack stack, Weather weather) implements RecipeInput {
        @Override
        public ItemStack getItem(int slot) {
            return this.stack;
        }

        @Override
        public int size() {
            return 1;
        }
    }

    public static Optional<WeatheringRecipe> find(Level level, ItemStack stack, Weather weather) {
        return stack.isEmpty() ? Optional.empty()
                : level.getRecipeManager().getRecipeFor(ModContent.WEATHERING.get(), new Input(stack, weather), level).map(RecipeHolder::value);
    }

    /** Whether any weather does something to this item. */
    public static boolean isIngredient(Level level, ItemStack stack) {
        return all(level).anyMatch(recipe -> recipe.ingredient().test(stack));
    }

    public static Stream<WeatheringRecipe> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModContent.WEATHERING.get()).stream().map(RecipeHolder::value);
    }

    @Override
    public boolean matches(Input input, Level level) {
        return input.weather() == this.weather && this.ingredient.test(input.stack());
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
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
        public MapCodec<WeatheringRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WeatheringRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
