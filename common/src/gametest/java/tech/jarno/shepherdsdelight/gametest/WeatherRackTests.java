package tech.jarno.shepherdsdelight.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import tech.jarno.shepherdsdelight.Forecast;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.Weather;
import tech.jarno.shepherdsdelight.block.FourSkiesPieBlock;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.block.WeathervaneBlock;
import tech.jarno.shepherdsdelight.recipe.WeatheringRecipe;

/**
 * The game tests, shared by every loader. They run with Farmer's Delight where it exists, and with the vanilla stand-ins
 * where it doesn't.
 */
public final class WeatherRackTests {
    public static final String STRUCTURE = "shepherdsdelight:empty";

    /** The weather is shared by the whole world, so the tests run in batches by the sky they need. */
    public enum Sky {
        ANY, SUN, NIGHT, RAIN, SNOW, DESERT_RAIN, CHANGING, LIGHTNING, FORECAST, RED_SKY;

        public String batch() {
            return "shepherdsdelight." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** One test function. The loaders register them under these names. */
    public record TestCase(String name, Sky sky, int maxTicks, Consumer<GameTestHelper> test) {
        public Consumer<GameTestHelper> function() {
            return helper -> {
                setSky(helper, this.sky);
                this.test.accept(helper);
            };
        }
    }

    public static final List<TestCase> TESTS = List.of(
            new TestCase("sun_dries_food", Sky.SUN, 2800, WeatherRackTests::sunDriesFood),
            new TestCase("a_roof_blocks_the_sun_but_glass_does_not", Sky.SUN, 1600, WeatherRackTests::aRoofBlocksTheSunButGlassDoesNot),
            new TestCase("nothing_dries_at_night", Sky.NIGHT, 1600, WeatherRackTests::nothingDriesAtNight),
            new TestCase("rain_steeps_food_unless_covered", Sky.RAIN, 1600, WeatherRackTests::rainSteepsFoodUnlessCovered),
            new TestCase("snow_freezes_food", Sky.SNOW, 1600, WeatherRackTests::snowFreezesFood),
            new TestCase("deserts_stay_sunny_when_it_rains_elsewhere", Sky.DESERT_RAIN, 1600, WeatherRackTests::desertsStaySunnyWhenItRainsElsewhere),
            new TestCase("progress_pauses_in_other_weather", Sky.CHANGING, 4000, WeatherRackTests::progressPausesInOtherWeather),
            new TestCase("lightning_cooks_nearby_racks", Sky.LIGHTNING, 100, WeatherRackTests::lightningCooksNearbyRacks),
            new TestCase("right_clicking_places_and_collects", Sky.LIGHTNING, 100, WeatherRackTests::rightClickingPlacesAndCollects),
            new TestCase("hoppers_fill_and_empty_the_rack", Sky.LIGHTNING, 300, WeatherRackTests::hoppersFillAndEmptyTheRack),
            new TestCase("food_that_does_not_fit_in_a_hopper_stays_done", Sky.SUN, 1600, WeatherRackTests::foodThatDoesNotFitInAHopperStaysDone),
            new TestCase("comparators_count_what_is_done", Sky.LIGHTNING, 100, WeatherRackTests::comparatorsCountWhatIsDone),
            new TestCase("only_weatherable_items_fit", Sky.LIGHTNING, 100, WeatherRackTests::onlyWeatherableItemsFit),
            new TestCase("breaking_drops_the_rack_and_its_food", Sky.LIGHTNING, 100, WeatherRackTests::breakingDropsTheRackAndItsFood),
            new TestCase("progress_survives_saving", Sky.SUN, 1600, WeatherRackTests::progressSurvivesSaving),
            new TestCase("recipes_survive_the_trip_to_clients", Sky.ANY, 100, WeatherRackTests::recipesSurviveTheTripToClients),
            new TestCase("foods_give_their_bonus", Sky.ANY, 100, WeatherRackTests::foodsGiveTheirBonus),
            new TestCase("the_pie_can_be_eaten_and_cut", Sky.ANY, 100, WeatherRackTests::thePieCanBeEatenAndCut),
            new TestCase("only_whole_pies_drop", Sky.ANY, 100, WeatherRackTests::onlyWholePiesDrop),
            new TestCase("crafting_recipes_work", Sky.ANY, 100, WeatherRackTests::craftingRecipesWork),
            new TestCase("every_weather_has_its_advancement", Sky.ANY, 100, WeatherRackTests::everyWeatherHasItsAdvancement),
            new TestCase("the_weathervane_shows_what_is_coming", Sky.FORECAST, 2000, WeatherRackTests::theWeathervaneShowsWhatIsComing),
            new TestCase("the_weathervane_turns_red_before_a_dry_day", Sky.RED_SKY, 2000, WeatherRackTests::theWeathervaneTurnsRedBeforeADryDay));

    private static final BlockPos CENTER = new BlockPos(4, 1, 4);

    /** Only asked for while a test runs: this class can load before Farmer's Delight has registered anything. */
    private static boolean hasFarmersDelight() {
        return BuiltInRegistries.ITEM.getOptional(farmersDelight("tomato")).isPresent();
    }

    // --- Sun ---

    private static void sunDriesFood(GameTestHelper helper) {
        Item food = hasFarmersDelight() ? BuiltInRegistries.ITEM.get(farmersDelight("tomato")) : Items.BEEF;
        Item dried = hasFarmersDelight() ? ModContent.SUN_DRIED_TOMATOES.get() : ModContent.JERKY.get();
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.BEEF, Items.MUTTON, food, Items.KELP);
        WeatherRackBlockEntity fish = rack(helper, CENTER.east(2), Biomes.PLAINS, Items.COD, Items.SALMON);
        helper.runAtTickTime(1100, () -> assertSlots(helper, rack, Items.BEEF, Items.MUTTON, food, Items.KELP));
        helper.runAtTickTime(2300, () -> {
            assertSlots(helper, rack, Items.BEEF, Items.MUTTON, food, Items.DRIED_KELP);
            assertSlots(helper, fish, Items.COD, Items.SALMON);
        });
        helper.runAtTickTime(2600, () -> {
            assertSlots(helper, rack, ModContent.JERKY.get(), ModContent.JERKY.get(), dried, Items.DRIED_KELP);
            assertSlots(helper, fish, ModContent.DRIED_FISH.get(), ModContent.DRIED_FISH.get());
            helper.succeed();
        });
    }

    private static void aRoofBlocksTheSunButGlassDoesNot(GameTestHelper helper) {
        BlockPos indoors = new BlockPos(1, 1, 1);
        BlockPos greenhouse = new BlockPos(7, 1, 7);
        WeatherRackBlockEntity roofed = rack(helper, indoors, Biomes.PLAINS, Items.KELP);
        WeatherRackBlockEntity glazed = rack(helper, greenhouse, Biomes.PLAINS, Items.KELP);
        helper.setBlock(indoors.above(3), Blocks.STONE);
        helper.setBlock(greenhouse.above(3), Blocks.GLASS);
        helper.runAtTickTime(1500, () -> {
            assertSlots(helper, roofed, Items.KELP);
            assertSlots(helper, glazed, Items.DRIED_KELP);
            helper.succeed();
        });
    }

    private static void nothingDriesAtNight(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.KELP);
        helper.runAtTickTime(1500, () -> {
            assertSlots(helper, rack, Items.KELP);
            helper.succeed();
        });
    }

    // --- Rain and snow ---

    private static void rainSteepsFoodUnlessCovered(GameTestHelper helper) {
        BlockPos greenhouse = new BlockPos(7, 1, 7);
        WeatherRackBlockEntity open = rack(helper, new BlockPos(1, 1, 1), Biomes.PLAINS, Items.DRIED_KELP, Items.KELP, Items.SWEET_BERRIES);
        WeatherRackBlockEntity glazed = rack(helper, greenhouse, Biomes.PLAINS, Items.DRIED_KELP, Items.KELP);
        helper.setBlock(greenhouse.above(3), Blocks.GLASS);
        helper.runAtTickTime(1500, () -> {
            assertSlots(helper, open, ModContent.RAINDROP_CAKE.get(), Items.KELP, Items.SWEET_BERRIES);
            assertSlots(helper, glazed, Items.DRIED_KELP, Items.KELP);
            helper.succeed();
        });
    }

    private static void snowFreezesFood(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.SNOWY_PLAINS, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.DRIED_KELP, Items.APPLE);
        helper.runAtTickTime(1500, () -> {
            assertSlots(helper, rack, ModContent.BERRY_SNOW_CONE.get(), ModContent.BERRY_SNOW_CONE.get(), Items.DRIED_KELP,
                    ModContent.FROSTED_APPLE.get());
            helper.succeed();
        });
    }

    private static void desertsStaySunnyWhenItRainsElsewhere(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.DESERT, Items.KELP);
        helper.runAtTickTime(1500, () -> {
            helper.assertTrue(helper.getLevel().isRaining(), "It should be raining");
            assertSlots(helper, rack, Items.DRIED_KELP);
            helper.succeed();
        });
    }

    private static void progressPausesInOtherWeather(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.BEEF);
        helper.runAtTickTime(1500, () -> setRaining(helper, true));
        helper.runAtTickTime(2700, () -> {
            assertSlots(helper, rack, Items.BEEF);
            setRaining(helper, false);
        });
        // 1500 + 1000 ticks of sun is enough, 1000 on its own isn't.
        helper.runAtTickTime(3700, () -> {
            assertSlots(helper, rack, ModContent.JERKY.get());
            helper.succeed();
        });
    }

    // --- Lightning ---

    private static void lightningCooksNearbyRacks(GameTestHelper helper) {
        BlockPos rod = new BlockPos(1, 1, 1);
        BlockPos covered = new BlockPos(1, 1, 3);
        WeatherRackBlockEntity near = rack(helper, new BlockPos(4, 1, 1), Biomes.PLAINS, Items.BEEF, Items.POTATO, Items.KELP, Items.BREAD);
        WeatherRackBlockEntity far = rack(helper, new BlockPos(7, 1, 1), Biomes.PLAINS, Items.BEEF);
        WeatherRackBlockEntity roofed = rack(helper, covered, Biomes.PLAINS, Items.BEEF);
        helper.setBlock(covered.above(2), Blocks.STONE);
        BlockPos greenhouse = new BlockPos(3, 1, 3);
        WeatherRackBlockEntity glazed = rack(helper, greenhouse, Biomes.PLAINS, Items.BEEF);
        helper.setBlock(greenhouse.above(2), Blocks.GLASS);
        helper.setBlock(rod, BuiltInRegistries.BLOCK.get(new ResourceLocation("lightning_rod")));

        Vec3 strike = Vec3.atBottomCenterOf(helper.absolutePos(rod.above()));
        // The game works out the light on another thread, so the roof needs a moment before it's dark below
        helper.runAtTickTime(20, () -> run(helper, String.format(Locale.ROOT, "summon lightning_bolt %.1f %.1f %.1f", strike.x, strike.y, strike.z)));

        helper.runAtTickTime(60, () -> {
            assertSlots(helper, near, ModContent.THUNDER_STEAK.get(), ModContent.ZAPPED_POTATO.get(), Items.KELP, ModContent.THUNDER_TOAST.get());
            assertSlots(helper, far, Items.BEEF);
            assertSlots(helper, roofed, Items.BEEF);
            assertSlots(helper, glazed, ModContent.THUNDER_STEAK.get());
            helper.assertBlockPresent(ModContent.WEATHER_RACK.get(), new BlockPos(4, 1, 1));
            helper.succeed();
        });
    }

    // --- Using the rack by hand ---

    private static void rightClickingPlacesAndCollects(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS);
        Player player = helper.makeMockSurvivalPlayer();

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 6));
        for (int i = 0; i < WeatherRackBlockEntity.SLOTS; i++) {
            helper.useBlock(CENTER, player);
        }
        assertSlots(helper, rack, Items.BEEF, Items.BEEF, Items.BEEF, Items.BEEF);
        assertEqual(helper, player.getMainHandItem().getCount(), 2, "beef left in hand");

        // Nothing is finished, so one more click takes one piece back.
        helper.useBlock(CENTER, player);
        assertEqual(helper, player.getInventory().countItem(Items.BEEF), 3, "beef after taking one back");

        rack.onLightningStrike(helper.getLevel());
        rack.place(new ItemStack(Items.KELP));
        player.getInventory().clearContent();
        helper.useBlock(CENTER, player);
        assertEqual(helper, player.getInventory().countItem(ModContent.THUNDER_STEAK.get()), 3, "finished steaks collected");
        // The unfinished kelp stays put.
        assertSlots(helper, rack, Items.AIR, Items.AIR, Items.AIR, Items.KELP);
        helper.succeed();
    }

    private static void onlyWeatherableItemsFit(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS);
        helper.assertFalse(rack.canPlace(new ItemStack(Items.DIAMOND)), "Diamonds don't belong on the rack");
        helper.assertFalse(rack.canPlace(new ItemStack(ModContent.JERKY.get())), "Jerky is already done");

        Player player = helper.makeMockSurvivalPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        helper.useBlock(CENTER, player);
        helper.assertTrue(rack.isEmpty() && player.getMainHandItem().is(Items.DIAMOND), "The diamond should stay in the hand");

        rack.place(new ItemStack(Items.BEEF));
        helper.assertTrue(rack.isWeathering(0, Weather.SUN) && rack.isWeathering(0, Weather.LIGHTNING), "Sun and lightning should affect beef");
        helper.assertFalse(rack.isWeathering(0, Weather.RAIN) || rack.isWeathering(0, Weather.SNOW), "Rain and snow shouldn't affect beef");
        helper.succeed();
    }

    private static void breakingDropsTheRackAndItsFood(GameTestHelper helper) {
        rack(helper, CENTER, Biomes.PLAINS, Items.BEEF, Items.POTATO);
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
        helper.assertItemEntityCountIs(Items.BEEF, CENTER, 2, 1);
        helper.assertItemEntityCountIs(Items.POTATO, CENTER, 2, 1);
        helper.assertItemEntityCountIs(ModContent.WEATHER_RACK_ITEM.get(), CENTER, 2, 1);
        helper.succeed();
    }

    // --- Hoppers and comparators ---

    private static void hoppersFillAndEmptyTheRack(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS);
        helper.setBlock(CENTER.below(), Blocks.HOPPER);
        helper.setBlock(CENTER.west(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        Container out = (HopperBlockEntity) helper.getBlockEntity(CENTER.below());
        Container in = (HopperBlockEntity) helper.getBlockEntity(CENTER.west());
        in.setItem(0, new ItemStack(Items.DIAMOND));
        in.setItem(1, new ItemStack(Items.BEEF, 6));
        helper.runAtTickTime(80, () -> {
            // One piece on each spot, nothing that isn't food, and nothing leaves the rack before it's done.
            assertSlots(helper, rack, Items.BEEF, Items.BEEF, Items.BEEF, Items.BEEF);
            helper.assertTrue(rack.getItem(0).getCount() == 1 && rack.getItem(3).getCount() == 1, "Every spot should have one piece of food");
            assertEqual(helper, in.countItem(Items.BEEF), 2, "beef that waits for room");
            assertEqual(helper, in.countItem(Items.DIAMOND), 1, "diamonds that stay in the hopper");
            helper.assertTrue(out.isEmpty(), "Raw beef should stay on the rack");
            rack.onLightningStrike(helper.getLevel());
        });
        helper.runAtTickTime(200, () -> {
            assertEqual(helper, out.countItem(ModContent.THUNDER_STEAK.get()), 4, "steaks in the hopper below");
            assertEqual(helper, out.countItem(Items.BEEF), 0, "raw beef in the hopper below");
            assertSlots(helper, rack, Items.BEEF, Items.BEEF, Items.AIR, Items.AIR);
            helper.assertTrue(rack.isWeathering(0, Weather.SUN), "Sun should affect beef from a hopper");
            helper.assertTrue(in.countItem(Items.BEEF) == 0 && in.countItem(Items.DIAMOND) == 1, "Only the diamond should be left");
            helper.succeed();
        });
    }

    private static void foodThatDoesNotFitInAHopperStaysDone(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.KELP);
        helper.setBlock(CENTER.below(), Blocks.HOPPER);
        Container hopper = (HopperBlockEntity) helper.getBlockEntity(CENTER.below());
        for (int i = 0; i < hopper.getContainerSize(); i++) {
            hopper.setItem(i, new ItemStack(Items.DIAMOND));
        }
        helper.runAtTickTime(1400, () -> {
            assertSlots(helper, rack, Items.DRIED_KELP);
            // Pipes of other mods take food to see whether they can, and put it back.
            Container container = (Container) rack;
            ItemStack before = container.getItem(0);
            ItemStack copy = before.copy();
            container.setItem(0, copy);
            copy.shrink(1);
            container.setItem(0, copy);
            helper.assertTrue(rack.isEmpty(), "The rack should be empty for a moment");
            container.setItem(0, before);
            ItemStack removed = container.removeItem(0, 1);
            helper.assertTrue(rack.isEmpty() && removed.is(Items.DRIED_KELP), "The dried kelp should come off");
            container.setItem(0, removed);
            assertSlots(helper, rack, Items.DRIED_KELP);
            hopper.setItem(4, ItemStack.EMPTY);
        });
        helper.runAtTickTime(1450, () -> {
            helper.assertTrue(rack.isEmpty() && hopper.getItem(4).is(Items.DRIED_KELP), "The hopper should take the dried kelp once it has room");
            // Dried kelp from a hopper isn't done: it waits for the rain.
            ((Container) rack).setItem(0, hopper.removeItem(4, 1));
        });
        helper.runAtTickTime(1500, () -> {
            assertSlots(helper, rack, Items.DRIED_KELP);
            helper.succeed();
        });
    }

    private static void comparatorsCountWhatIsDone(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.BEEF, Items.KELP, Items.POTATO);
        BlockPos pos = CENTER.east(2);
        helper.setBlock(CENTER.east(), Blocks.STONE); // Comparators also look through a block
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, Blocks.COMPARATOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        ComparatorBlockEntity comparator = (ComparatorBlockEntity) helper.getBlockEntity(pos);
        helper.runAtTickTime(10, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 0, "signal of food that is not done");
            rack.onLightningStrike(helper.getLevel());
        });
        helper.runAtTickTime(20, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 2, "signal of two pieces that are done");
            rack.collect();
        });
        helper.runAtTickTime(30, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 0, "signal after taking them");
            rack.place(new ItemStack(Items.BEEF));
            rack.onLightningStrike(helper.getLevel());
        });
        helper.runAtTickTime(40, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 1, "signal of one piece that is done");
            helper.setBlock(CENTER, Blocks.AIR);
        });
        helper.runAtTickTime(50, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 0, "signal without a rack");
            helper.succeed();
        });
    }

    // --- Saving and syncing ---

    private static void progressSurvivesSaving(GameTestHelper helper) {
        WeatherRackBlockEntity rack = rack(helper, CENTER, Biomes.PLAINS, Items.KELP);
        helper.runAtTickTime(800, () -> {
            CompoundTag saved = rack.saveWithFullMetadata();
            BlockEntity loaded = BlockEntity.loadStatic(helper.absolutePos(CENTER), helper.getBlockState(CENTER), saved);
            assertEqual(helper, loaded.saveWithFullMetadata(), saved, "saved data");
            helper.getLevel().setBlockEntity(loaded);
        });
        // Restarting from zero would need 2000 ticks.
        helper.runAtTickTime(1400, () -> {
            assertSlots(helper, (WeatherRackBlockEntity) helper.getBlockEntity(CENTER), Items.DRIED_KELP);
            helper.succeed();
        });
    }

    private static void recipesSurviveTheTripToClients(GameTestHelper helper) {
        List<WeatheringRecipe> recipes = WeatheringRecipe.all(helper.getLevel()).toList();
        assertEqual(helper, recipes.size(), 10, "number of weathering recipes");
        for (WeatheringRecipe recipe : recipes) {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            ModContent.WEATHERING_SERIALIZER.get().toNetwork(buffer, recipe);
            WeatheringRecipe copy = ModContent.WEATHERING_SERIALIZER.get().fromNetwork(recipe.id(), buffer);
            helper.assertTrue(copy.weather() == recipe.weather() && copy.time() == recipe.time() && ItemStack.matches(copy.result(), recipe.result())
                    && sameItems(copy, recipe), recipe + " changed in transit");
        }
        helper.succeed();
    }

    private static boolean sameItems(WeatheringRecipe a, WeatheringRecipe b) {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).allMatch(stack -> a.ingredient().test(stack) == b.ingredient().test(stack));
    }

    // --- Food ---

    private static void foodsGiveTheirBonus(GameTestHelper helper) {
        helper.assertFalse(eat(helper, ModContent.RAINDROP_CAKE.get()).isOnFire(), "Raindrop cake should put out fire");
        helper.assertTrue(eat(helper, ModContent.JERKY.get()).isOnFire(), "Jerky shouldn't put out fire");
        helper.assertTrue(eat(helper, ModContent.BERRY_SNOW_CONE.get()).hasEffect(MobEffects.FIRE_RESISTANCE), "Snow cone should give fire resistance");
        helper.assertTrue(eat(helper, ModContent.THUNDER_STEAK.get()).hasEffect(MobEffects.MOVEMENT_SPEED), "Thunder steak should give speed");
        helper.assertTrue(eat(helper, ModContent.ZAPPED_POTATO.get()).hasEffect(MobEffects.MOVEMENT_SPEED), "Zapped potato should give speed");
        helper.assertTrue(eat(helper, ModContent.THUNDER_TOAST.get()).hasEffect(MobEffects.MOVEMENT_SPEED), "Thunder toast should give speed");
        helper.assertTrue(eat(helper, ModContent.FROSTED_APPLE.get()).hasEffect(MobEffects.FIRE_RESISTANCE), "Frosted apple should give fire resistance");
        assertEqual(helper, eat(helper, ModContent.DRIED_FISH.get()).getFoodData().getFoodLevel(), 5 + 4, "hunger after dried fish");
        helper.assertTrue(eat(helper, ModContent.FOUR_SKIES_PIE_SLICE.get()).hasEffect(pieEffect()), "Pie should give its effect");

        Player player = helper.makeMockSurvivalPlayer();
        assertEqual(helper, new ItemStack(ModContent.SUN_DRIED_TOMATOES.get()).getUseDuration(), 10, "ticks to eat sun-dried tomatoes");
        assertEqual(helper, new ItemStack(ModContent.DRIED_FISH.get()).getUseDuration(), 10, "ticks to eat dried fish");
        assertEqual(helper, new ItemStack(ModContent.THUNDER_STEAK.get()).getUseDuration(), 32, "ticks to eat a steak");
        helper.succeed();
    }

    private static Player eat(GameTestHelper helper, Item food) {
        Player player = helper.makeMockSurvivalPlayer();
        player.getFoodData().setFoodLevel(5);
        player.setSecondsOnFire(10);
        ItemStack stack = new ItemStack(food);
        stack.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(stack.isEmpty(), food + " should be used up");
        helper.assertTrue(player.getFoodData().getFoodLevel() > 5, food + " should fill you up");
        return player;
    }

    private static MobEffect pieEffect() {
        return hasFarmersDelight() ? BuiltInRegistries.MOB_EFFECT.getOptional(farmersDelight("nourishment")).orElseThrow() : MobEffects.ABSORPTION;
    }

    private static void thePieCanBeEatenAndCut(GameTestHelper helper) {
        helper.setBlock(CENTER, ModContent.FOUR_SKIES_PIE.get());
        Player player = helper.makeMockSurvivalPlayer();
        helper.useBlock(CENTER, player);
        helper.assertBlockProperty(CENTER, FourSkiesPieBlock.BITES, 0); // Not hungry yet.

        player.getFoodData().setFoodLevel(5);
        helper.useBlock(CENTER, player);
        helper.assertBlockProperty(CENTER, FourSkiesPieBlock.BITES, 1);
        assertEqual(helper, player.getFoodData().getFoodLevel(), 5 + FourSkiesPieBlock.SLICE_NUTRITION, "hunger after one bite");
        helper.assertTrue(player.hasEffect(pieEffect()), "A bite should give the pie's effect");

        int slices = 3;
        if (hasFarmersDelight()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(farmersDelight("iron_knife"))));
            helper.useBlock(CENTER, player);
            helper.assertBlockProperty(CENTER, FourSkiesPieBlock.BITES, 2);
            helper.assertItemEntityCountIs(ModContent.FOUR_SKIES_PIE_SLICE.get(), CENTER, 2, 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            slices--;
        }
        for (int i = 0; i < slices; i++) {
            player.getFoodData().setFoodLevel(5);
            helper.useBlock(CENTER, player);
        }
        helper.assertBlockPresent(Blocks.AIR, CENTER);
        helper.succeed();
    }

    private static void onlyWholePiesDrop(GameTestHelper helper) {
        BlockPos cut = CENTER.east(4);
        helper.setBlock(CENTER, ModContent.FOUR_SKIES_PIE.get());
        helper.setBlock(cut, ModContent.FOUR_SKIES_PIE.get().defaultBlockState().setValue(FourSkiesPieBlock.BITES, 1));
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
        helper.getLevel().destroyBlock(helper.absolutePos(cut), true);
        helper.assertItemEntityPresent(ModContent.FOUR_SKIES_PIE_ITEM.get(), CENTER, 1);
        helper.assertItemEntityNotPresent(ModContent.FOUR_SKIES_PIE_ITEM.get(), cut, 1);
        helper.succeed();
    }

    private static void craftingRecipesWork(GameTestHelper helper) {
        assertCraftsRack(helper, Items.STRING);
        assertCraftsPie(helper, Items.BREAD);
        if (hasFarmersDelight()) {
            assertCraftsRack(helper, BuiltInRegistries.ITEM.get(farmersDelight("canvas")));
            assertCraftsPie(helper, BuiltInRegistries.ITEM.get(farmersDelight("pie_crust")));
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ShepherdsDelight.id("cutting/four_skies_pie")).isPresent(), "The cutting board recipe should load");
        }
        assertCrafts(helper, ModContent.WEATHERVANE_ITEM.get(), 3, 3,
                Items.COPPER_INGOT, Items.RED_WOOL, Items.COPPER_INGOT,
                Items.AIR, Items.COPPER_INGOT, Items.AIR,
                Items.AIR, Items.COPPER_INGOT, Items.AIR);
        Item slice = ModContent.FOUR_SKIES_PIE_SLICE.get();
        assertCrafts(helper, ModContent.FOUR_SKIES_PIE_ITEM.get(), 2, 2, slice, slice, slice, slice);
        // Two sun foods and no lightning food isn't a Four Skies Pie.
        helper.assertTrue(craft(helper, 3, 2, ModContent.JERKY.get(), ModContent.RAINDROP_CAKE.get(), ModContent.BERRY_SNOW_CONE.get(),
                ModContent.SUN_DRIED_TOMATOES.get(), Items.BREAD, Items.AIR).isEmpty(), "The pie needs all four skies");
        helper.succeed();
    }

    private static void assertCraftsRack(GameTestHelper helper, Item mesh) {
        assertCrafts(helper, ModContent.WEATHER_RACK_ITEM.get(), 3, 3,
                Items.STICK, Items.STICK, Items.STICK,
                Items.COPPER_INGOT, mesh, Items.COPPER_INGOT,
                Items.OAK_PLANKS, Items.AIR, Items.OAK_PLANKS);
    }

    private static void assertCraftsPie(GameTestHelper helper, Item crust) {
        assertCrafts(helper, ModContent.FOUR_SKIES_PIE_ITEM.get(), 3, 2,
                ModContent.JERKY.get(), ModContent.RAINDROP_CAKE.get(), ModContent.BERRY_SNOW_CONE.get(),
                ModContent.ZAPPED_POTATO.get(), crust, Items.AIR);
    }

    private static void assertCrafts(GameTestHelper helper, Item result, int width, int height, ItemLike... grid) {
        ItemStack crafted = craft(helper, width, height, grid);
        helper.assertTrue(crafted.is(result), "Expected " + result + " but crafted " + crafted);
    }

    private static ItemStack craft(GameTestHelper helper, int width, int height, ItemLike... grid) {
        TransientCraftingContainer input = new TransientCraftingContainer(NO_MENU, width, height);
        for (int i = 0; i < grid.length; i++) {
            input.setItem(i, new ItemStack(grid[i]));
        }
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.assemble(input, helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    // --- Weathervane ---

    private static void theWeathervaneShowsWhatIsComing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(CENTER.below(), Blocks.STONE);
        helper.setBlock(CENTER, ModContent.WEATHERVANE.get());
        List<Step> steps = List.of(
                new Step("a long dry spell", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, false, 50000, false, 50000)),
                new Step("rain in four minutes", Forecast.RAIN, () -> setForecast(helper, Biomes.PLAINS, false, 4800, false, 50000)),
                new Step("rain in six minutes", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, false, 7200, false, 50000)),
                new Step("snow in four minutes", Forecast.SNOW, () -> setForecast(helper, Biomes.SNOWY_PLAINS, false, 4800, false, 50000)),
                new Step("rain that never reaches the desert", Forecast.SUN, () -> setForecast(helper, Biomes.DESERT, false, 4800, false, 4800)),
                new Step("a thunderstorm in four minutes", Forecast.LIGHTNING, () -> setForecast(helper, Biomes.PLAINS, false, 4800, false, 4800)),
                new Step("thunder without rain", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, false, 50000, true, 50000)),
                new Step("rain that goes on", Forecast.RAIN, () -> setForecast(helper, Biomes.PLAINS, true, 50000, false, 50000)),
                new Step("rain that stops in four minutes", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, true, 4800, false, 50000)),
                new Step("a storm that calms down", Forecast.RAIN, () -> setForecast(helper, Biomes.PLAINS, true, 50000, true, 4800)),
                new Step("a command that clears the sky for four minutes", Forecast.LIGHTNING, () -> run(helper, "weather clear 4800")),
                new Step("a command that clears the sky for a long time", Forecast.SUN, () -> run(helper, "weather clear 50000")),
                new Step("rain that the game rule holds back", Forecast.SUN, () -> {
                    setForecast(helper, Biomes.PLAINS, false, 4800, false, 50000);
                    level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
                }),
                new Step("rain that the game rule keeps going", Forecast.RAIN, () -> setForecast(helper, Biomes.PLAINS, true, 4800, false, 50000)),
                new Step("a roof", Forecast.NONE, () -> {
                    level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(true, level.getServer());
                    helper.setBlock(CENTER.above(2), Blocks.STONE);
                }));
        runSteps(helper, steps, () -> {
            helper.setBlock(CENTER.below(), Blocks.AIR);
            helper.assertBlockPresent(Blocks.AIR, CENTER);
            helper.assertItemEntityPresent(ModContent.WEATHERVANE_ITEM.get(), CENTER, 2);
            helper.succeed();
        });
    }

    private static void theWeathervaneTurnsRedBeforeADryDay(GameTestHelper helper) {
        BlockPos pos = CENTER.east();
        helper.setBlock(CENTER, ModContent.WEATHERVANE.get());
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, Blocks.COMPARATOR.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        ComparatorBlockEntity comparator = (ComparatorBlockEntity) helper.getBlockEntity(pos);
        List<Step> steps = List.of(
                // The next day ends 23000 ticks after 13000, and 13000 ticks after 23000.
                new Step("a dry day after the evening", Forecast.RED, () -> {
                    run(helper, "time set 13000");
                    setForecast(helper, Biomes.PLAINS, false, 24000, false, 50000);
                }),
                new Step("rain in the next afternoon", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, false, 22000, false, 50000)),
                new Step("rain tonight", Forecast.RAIN, () -> setForecast(helper, Biomes.PLAINS, false, 4800, false, 50000)),
                new Step("rain that stops tonight", Forecast.SUN, () -> setForecast(helper, Biomes.PLAINS, true, 4800, false, 50000)),
                new Step("a desert, where it never rains", Forecast.RED, () -> setForecast(helper, Biomes.DESERT, false, 4800, false, 4800)),
                new Step("a dry day after the night", Forecast.RED, () -> {
                    run(helper, "time set 23000");
                    setForecast(helper, Biomes.PLAINS, false, 14000, false, 50000);
                }),
                new Step("the next morning", Forecast.SUN, () -> {
                    run(helper, "time set 1000");
                    setForecast(helper, Biomes.PLAINS, false, 50000, false, 50000);
                }),
                new Step("the next evening", Forecast.RED, () -> run(helper, "time set 36100")));
        runSteps(helper, steps, () -> {
            assertEqual(helper, comparator.getOutputSignal(), 5, "signal of a red weathervane");
            assertEqual(helper, helper.getBlockState(CENTER).getLightEmission(), 7, "light of a red weathervane");
            helper.succeed();
        });
    }

    /** Something that changes the weather, and what the weathervane has to show a moment later. */
    private record Step(String name, Forecast expected, Runnable change) {
    }

    /** After a second the weathervane has looked at the sky. Then this waits for it, because the game works out the light on another thread. */
    private static void runSteps(GameTestHelper helper, List<Step> steps, Runnable end) {
        GameTestSequence sequence = helper.startSequence();
        for (Step step : steps) {
            sequence.thenExecute(step.change()).thenIdle(28).thenWaitUntil(() -> assertEqual(helper, 
                    helper.getBlockState(CENTER).getValue(WeathervaneBlock.FORECAST), step.expected(), "weathervane before " + step.name()));
        }
        sequence.thenExecute(end);
    }

    /** When the rain and the thunder start or stop. The weathervane doesn't care about what falls from the sky right now. */
    private static void setForecast(GameTestHelper helper, ResourceKey<Biome> biome, boolean raining, int rainTime, boolean thundering, int thunderTime) {
        fillBiome(helper, CENTER, biome);
        ServerLevelData weather = helper.getLevel().getServer().getWorldData().overworldData();
        weather.setClearWeatherTime(0);
        weather.setRaining(raining);
        weather.setRainTime(rainTime);
        weather.setThundering(thundering);
        weather.setThunderTime(thunderTime);
    }

    // --- Advancements ---

    private static void everyWeatherHasItsAdvancement(GameTestHelper helper) {
        // Forge can't let a mock player join, so this one never does
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-player"));
        new ServerGamePacketListenerImpl(helper.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), player); // Gives the player a connection to nowhere
        assertUnlocks(helper, player, "root", ModContent.WEATHER_RACK_ITEM.get());
        assertUnlocks(helper, player, "sun", ModContent.DRIED_FISH.get());
        assertUnlocks(helper, player, "rain", ModContent.RAINDROP_CAKE.get());
        assertUnlocks(helper, player, "snow", ModContent.FROSTED_APPLE.get());
        assertUnlocks(helper, player, "lightning", ModContent.THUNDER_TOAST.get());
        assertUnlocks(helper, player, "four_skies_pie", ModContent.FOUR_SKIES_PIE_ITEM.get());
        helper.succeed();
    }

    private static void assertUnlocks(GameTestHelper helper, ServerPlayer player, String name, Item item) {
        Advancement advancement = helper.getLevel().getServer().getAdvancements().getAdvancement(ShepherdsDelight.id(name));
        helper.assertTrue(advancement != null, "There should be an advancement " + name);
        helper.assertFalse(player.getAdvancements().getOrStartProgress(advancement).isDone(), name + " shouldn't be done yet");
        player.getInventory().clearContent();
        ItemStack stack = new ItemStack(item);
        player.getInventory().setItem(0, stack);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), item + " should unlock " + name);
    }

    // --- Helpers ---

    /** A crafting grid tells its menu about every change. This one doesn't care. */
    private static final AbstractContainerMenu NO_MENU = new AbstractContainerMenu(null, -1) {
        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public void slotsChanged(Container container) {
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    };

    private static void assertEqual(GameTestHelper helper, Object actual, Object expected, String what) {
        helper.assertTrue(actual.equals(expected), "Expected " + what + " to be " + expected + " but was " + actual);
    }

    private static ResourceLocation farmersDelight(String name) {
        return new ResourceLocation(ShepherdsDelight.FARMERS_DELIGHT, name);
    }

    private static WeatherRackBlockEntity rack(GameTestHelper helper, BlockPos pos, ResourceKey<Biome> biome, Item... food) {
        fillBiome(helper, pos, biome);
        Block rackBlock = ModContent.WEATHER_RACK.get();
        helper.setBlock(pos, rackBlock);
        WeatherRackBlockEntity rack = (WeatherRackBlockEntity) helper.getBlockEntity(pos);
        for (Item item : food) {
            helper.assertTrue(rack.canPlace(new ItemStack(item)), item + " should fit on the rack");
            rack.place(new ItemStack(item));
        }
        return rack;
    }

    private static void fillBiome(GameTestHelper helper, BlockPos pos, ResourceKey<Biome> biome) {
        BlockPos from = helper.absolutePos(pos).offset(-8, -4, -8);
        BlockPos to = helper.absolutePos(pos).offset(8, 8, 8);
        run(helper, "fillbiome " + from.toShortString().replace(",", "") + " " + to.toShortString().replace(",", "") + " " + biome.location());
    }

    private static void assertSlots(GameTestHelper helper, WeatherRackBlockEntity rack, Item... expected) {
        for (int i = 0; i < expected.length; i++) {
            helper.assertTrue(rack.getItem(i).is(expected[i]), "Slot " + i + " should hold " + expected[i] + " but holds " + rack.getItem(i));
        }
    }

    private static void setSky(GameTestHelper helper, Sky sky) {
        run(helper, "gamerule doDaylightCycle false");
        run(helper, "gamerule doWeatherCycle " + (sky == Sky.FORECAST || sky == Sky.RED_SKY));
        run(helper, "time set " + (sky == Sky.NIGHT || sky == Sky.LIGHTNING ? "midnight" : "noon"));
        setRaining(helper, sky == Sky.RAIN || sky == Sky.SNOW || sky == Sky.DESERT_RAIN);
    }

    /** Skips the few seconds in which the sky slowly changes. */
    private static void setRaining(GameTestHelper helper, boolean raining) {
        run(helper, "weather " + (raining ? "rain" : "clear"));
        helper.getLevel().setRainLevel(raining ? 1.0F : 0.0F);
    }

    private static void run(GameTestHelper helper, String command) {
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(helper.getLevel()), command);
    }
}
