package tech.jarno.shepherdsdelight.forge.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.gametest.WeatherRackTests;

/** A test-only mod that registers the shared game tests on Forge. Only part of the gametest source set, so never shipped. */
@Mod(ForgeWeatherRackTests.MOD_ID)
public final class ForgeWeatherRackTests {
    public static final String MOD_ID = "shepherdsdelight_gametest";

    public ForgeWeatherRackTests(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event -> event.register(Registries.TEST_FUNCTION, registry ->
                WeatherRackTests.TESTS.forEach(test -> registry.register(ShepherdsDelight.id(test.name()), test.function()))));
    }
}
