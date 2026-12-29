package tech.jarno.shepherdsdelight.neoforge.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** Registers the shared game tests on NeoForge. Only part of the gametest source set, so never shipped. */
@GameTestHolder(ShepherdsDelight.MOD_ID)
public final class NeoForgeWeatherRackTests {
    private NeoForgeWeatherRackTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return WeatherRackTests.TESTS.stream().map(test -> new TestFunction(test.sky().batch(), "shepherdsdelight." + test.name(),
                WeatherRackTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, false, 1, 1, true, test.function())).toList();
    }
}
