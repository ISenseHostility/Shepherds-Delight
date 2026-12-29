package tech.jarno.shepherdsdelight.neoforge.gametest;

import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** Registers the shared game tests on NeoForge. Only part of the gametest source set, so never shipped. */
@EventBusSubscriber(modid = ShepherdsDelight.MOD_ID)
public final class NeoForgeWeatherRackTests {
    private NeoForgeWeatherRackTests() {
    }

    @SubscribeEvent
    public static void registerTestFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry ->
                WeatherRackTests.TESTS.forEach(test -> registry.register(ShepherdsDelight.id(test.name()), test.function())));
    }
}
