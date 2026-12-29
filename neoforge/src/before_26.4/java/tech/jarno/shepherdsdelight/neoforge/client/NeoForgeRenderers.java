package tech.jarno.shepherdsdelight.neoforge.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new));
    }
}
