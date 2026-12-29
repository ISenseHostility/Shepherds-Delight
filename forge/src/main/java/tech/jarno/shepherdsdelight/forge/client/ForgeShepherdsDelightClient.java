package tech.jarno.shepherdsdelight.forge.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

/** Only loaded on the client. */
public final class ForgeShepherdsDelightClient {
    private ForgeShepherdsDelightClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new));
    }
}
