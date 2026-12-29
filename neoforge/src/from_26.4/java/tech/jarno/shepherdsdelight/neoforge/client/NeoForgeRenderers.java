package tech.jarno.shepherdsdelight.neoforge.client;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        BlockEntityRendererProvider<WeatherRackBlockEntity, WeatherRackRenderer.State> provider = WeatherRackRenderer::new;
        modBus.addListener((RegisterEvent event) ->
                event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, ShepherdsDelight.id("weather_rack"), () -> provider));
    }
}
