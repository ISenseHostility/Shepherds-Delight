package tech.jarno.shepherdsdelight;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import tech.jarno.shepherdsdelight.block.FourSkiesPieBlock;
import tech.jarno.shepherdsdelight.block.HintBlockItem;
import tech.jarno.shepherdsdelight.block.WeatherRackBlock;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.block.WeathervaneBlock;
import tech.jarno.shepherdsdelight.food.FoodBonus;
import tech.jarno.shepherdsdelight.food.SkyFoodItem;
import tech.jarno.shepherdsdelight.platform.Platform;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/** Everything the mod registers. Each loader hands the entries to the game in its own way, see {@link #register}. */
public final class ModContent {
    private static final List<Entry<?>> ENTRIES = new ArrayList<>();

    /** Seconds. A normal food takes 1.6. */
    private static final float QUICK_BITE = 0.5F;
    private static final float QUICK = 0.8F;
    private static final float NORMAL = 1.6F;

    // Blocks
    public static final Entry<WeatherRackBlock> WEATHER_RACK = block("weather_rack", WeatherRackBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).strength(1.5F).noOcclusion());
    public static final Entry<FourSkiesPieBlock> FOUR_SKIES_PIE = block("four_skies_pie", FourSkiesPieBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CAKE));
    public static final Entry<WeathervaneBlock> WEATHERVANE = block("weathervane", WeathervaneBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN).strength(1.5F).lightLevel(WeathervaneBlock::light));

    public static final Entry<BlockEntityType<WeatherRackBlockEntity>> WEATHER_RACK_ENTITY = add(Registries.BLOCK_ENTITY_TYPE, "weather_rack",
            () -> Platform.INSTANCE.blockEntityType(WeatherRackBlockEntity::new, WEATHER_RACK.get()));

    // Items
    public static final Entry<Item> WEATHER_RACK_ITEM = item("weather_rack", properties -> new HintBlockItem(WEATHER_RACK.get(), "weather_rack", properties));

    // Sun: light food that's gone in a bite.
    public static final Entry<Item> SUN_DRIED_TOMATOES = item("sun_dried_tomatoes", properties -> new Item(food(properties, 3, 0.6F, QUICK_BITE, false)));
    public static final Entry<Item> JERKY = item("jerky", properties -> new Item(food(properties, 5, 0.8F, QUICK_BITE, false)));

    // Rain: puts out the fire on whoever eats it.
    public static final Entry<Item> RAINDROP_CAKE = item("raindrop_cake",
            properties -> new SkyFoodItem(food(properties, 3, 0.4F, QUICK, true), FoodBonus.DOUSE_FIRE));

    // Snow: a short Fire Resistance.
    public static final Entry<Item> BERRY_SNOW_CONE = item("berry_snow_cone",
            properties -> new SkyFoodItem(food(properties, 4, 0.4F, NORMAL, true), FoodBonus.effect(MobEffects.FIRE_RESISTANCE, 20 * 20, 0)));

    // Lightning: a filling meal with a jolt of Speed II.
    public static final Entry<Item> THUNDER_STEAK = item("thunder_steak",
            properties -> new SkyFoodItem(food(properties, 10, 0.9F, NORMAL, true), FoodBonus.effect(MobEffects.SPEED, 20 * 20, 1)));
    public static final Entry<Item> ZAPPED_POTATO = item("zapped_potato",
            properties -> new SkyFoodItem(food(properties, 7, 0.7F, NORMAL, true), FoodBonus.effect(MobEffects.SPEED, 10 * 20, 1)));

    // All four together.
    public static final Entry<Item> FOUR_SKIES_PIE_ITEM = item("four_skies_pie", properties -> new BlockItem(FOUR_SKIES_PIE.get(), properties.useBlockDescriptionPrefix()));
    public static final Entry<Item> FOUR_SKIES_PIE_SLICE = item("four_skies_pie_slice", properties -> new SkyFoodItem(
            food(properties, FourSkiesPieBlock.SLICE_NUTRITION, FourSkiesPieBlock.SLICE_SATURATION, NORMAL, false), FoodBonus.NOURISHMENT));

    // Added later. New items go last: Forge warns about worlds in which an old item had the number of a new one.
    public static final Entry<Item> DRIED_FISH = item("dried_fish", properties -> new Item(food(properties, 4, 0.8F, QUICK_BITE, false)));
    public static final Entry<Item> FROSTED_APPLE = item("frosted_apple",
            properties -> new SkyFoodItem(food(properties, 6, 0.4F, NORMAL, true), FoodBonus.effect(MobEffects.FIRE_RESISTANCE, 10 * 20, 0)));
    public static final Entry<Item> THUNDER_TOAST = item("thunder_toast",
            properties -> new SkyFoodItem(food(properties, 8, 0.7F, NORMAL, true), FoodBonus.effect(MobEffects.SPEED, 10 * 20, 1)));
    public static final Entry<Item> WEATHERVANE_ITEM = item("weathervane", properties -> new HintBlockItem(WEATHERVANE.get(), "weathervane", properties));

    // Recipes
    public static final Entry<RecipeType<WeatheringRecipe>> WEATHERING = add(Registries.RECIPE_TYPE, "weathering", () -> new RecipeType<>() {
        @Override
        public String toString() {
            return ShepherdsDelight.id("weathering").toString();
        }
    });
    public static final Entry<RecipeSerializer<WeatheringRecipe>> WEATHERING_SERIALIZER = add(Registries.RECIPE_SERIALIZER, "weathering",
            () -> new RecipeSerializer<>(WeatheringRecipe.CODEC, WeatheringRecipe.STREAM_CODEC));

    public static final Entry<CreativeModeTab> TAB = add(Registries.CREATIVE_MODE_TAB, "main", () -> Platform.INSTANCE.creativeTab(() -> items().toList())
            .title(Component.translatable("itemGroup.shepherdsdelight"))
            .icon(() -> WEATHER_RACK_ITEM.get().getDefaultInstance())
            .build());

    private ModContent() {
    }

    /** The registries this mod adds to, in the order they have to be filled. */
    public static Set<ResourceKey<? extends Registry<?>>> registries() {
        Set<ResourceKey<? extends Registry<?>>> registries = new LinkedHashSet<>();
        ENTRIES.forEach(entry -> registries.add(entry.registry));
        return registries;
    }

    /** Creates everything that belongs in the given registry and passes it to the sink. */
    public static void register(ResourceKey<? extends Registry<?>> registry, Sink sink) {
        for (Entry<?> entry : ENTRIES) {
            if (entry.registry.equals(registry)) {
                sink.register(entry.id, entry.create());
            }
        }
    }

    /** All items, in the order of the creative tab. */
    public static Stream<Item> items() {
        return ENTRIES.stream().filter(entry -> entry.registry.equals(Registries.ITEM)).map(entry -> (Item) entry.get());
    }

    private static Item.Properties food(Item.Properties properties, int nutrition, float saturation, float seconds, boolean alwaysEdible) {
        FoodProperties.Builder food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
        if (alwaysEdible) {
            food.alwaysEdible();
        }
        return properties.food(food.build(), Consumables.defaultFood().consumeSeconds(seconds).build());
    }

    private static <T extends Block> Entry<T> block(String name, Function<BlockBehaviour.Properties, T> factory, Supplier<BlockBehaviour.Properties> properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ShepherdsDelight.id(name));
        return add(Registries.BLOCK, name, () -> factory.apply(properties.get().setId(key)));
    }

    private static Entry<Item> item(String name, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ShepherdsDelight.id(name));
        return add(Registries.ITEM, name, () -> factory.apply(new Item.Properties().setId(key)));
    }

    private static <R, T extends R> Entry<T> add(ResourceKey<Registry<R>> registry, String name, Supplier<T> factory) {
        Entry<T> entry = new Entry<>(registry, ShepherdsDelight.id(name), factory);
        ENTRIES.add(entry);
        return entry;
    }

    @FunctionalInterface
    public interface Sink {
        void register(Identifier id, Object value);
    }

    /** Something to register. It only exists once its registry is being filled. */
    public static final class Entry<T> implements Supplier<T> {
        private final ResourceKey<? extends Registry<?>> registry;
        private final Identifier id;
        private final Supplier<T> factory;
        private T value;

        private Entry(ResourceKey<? extends Registry<?>> registry, Identifier id, Supplier<T> factory) {
            this.registry = registry;
            this.id = id;
            this.factory = factory;
        }

        private T create() {
            this.value = this.factory.get();
            return this.value;
        }

        @Override
        public T get() {
            if (this.value == null) {
                throw new IllegalStateException(this.id + " is not registered yet");
            }
            return this.value;
        }
    }
}
