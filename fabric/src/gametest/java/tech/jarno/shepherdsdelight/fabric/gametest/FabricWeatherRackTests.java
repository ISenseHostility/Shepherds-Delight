package tech.jarno.shepherdsdelight.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** Registers the shared game tests on Fabric. Only part of the gametest source set, so never shipped. */
public final class FabricWeatherRackTests implements ModInitializer {
    @Override
    public void onInitialize() {
        WeatherRackTests.TESTS.forEach(test -> Registry.register(BuiltInRegistries.TEST_FUNCTION, ShepherdsDelight.id(test.name()), test.function()));
    }
}
