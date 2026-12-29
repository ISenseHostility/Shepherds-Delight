package tech.jarno.shepherdsdelight.forge.client;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
public final class ForgeRenderers {
    private ForgeRenderers() {
    }

    public static void register(BusGroup modBus) {
        BlockEntityRendererProvider<WeatherRackBlockEntity, WeatherRackRenderer.State> provider = WeatherRackRenderer::new;
        RegisterEvent.getBus(modBus).addListener(event ->
                event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, ShepherdsDelight.id("weather_rack"), () -> provider));
    }
}
