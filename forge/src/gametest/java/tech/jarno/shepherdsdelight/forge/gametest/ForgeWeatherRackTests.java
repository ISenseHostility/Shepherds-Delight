package tech.jarno.shepherdsdelight.forge.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.gametest.GameTestPrefix;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** A test-only mod that registers the shared game tests on Forge. Only part of the gametest source set, so never shipped. */
@Mod(ForgeWeatherRackTests.MOD_ID)
@GameTestPrefix(ShepherdsDelight.MOD_ID)
public final class ForgeWeatherRackTests {
    public static final String MOD_ID = "shepherdsdelight_gametest";

    public ForgeWeatherRackTests(FMLJavaModLoadingContext context) {
        context.getModEventBus().addListener((RegisterGameTestsEvent event) -> event.register(ForgeWeatherRackTests.class));
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return WeatherRackTests.TESTS.stream().map(test -> new TestFunction(test.sky().batch(), "shepherdsdelight." + test.name(),
                WeatherRackTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, false, 1, 1, true, test.function())).toList();
    }
}
