package tech.jarno.shepherdsdelight.fabric.gametest;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** Registers the shared game tests on Fabric. Only part of the gametest source set, so never shipped. */
public final class FabricWeatherRackTests {
    @GameTestGenerator
    public Collection<TestFunction> tests() {
        return WeatherRackTests.TESTS.stream().map(test -> new TestFunction(test.sky().batch(), "shepherdsdelight." + test.name(),
                WeatherRackTests.STRUCTURE, Rotation.NONE, test.maxTicks(), 0L, true, false, 1, 1, true, test.function())).toList();
    }
}
