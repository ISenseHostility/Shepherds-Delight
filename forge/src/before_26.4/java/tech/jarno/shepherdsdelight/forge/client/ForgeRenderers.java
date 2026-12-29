package tech.jarno.shepherdsdelight.forge.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

public final class ForgeRenderers {
    private ForgeRenderers() {
    }

    public static void register(BusGroup modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event ->
                event.registerBlockEntityRenderer(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new));
    }
}
