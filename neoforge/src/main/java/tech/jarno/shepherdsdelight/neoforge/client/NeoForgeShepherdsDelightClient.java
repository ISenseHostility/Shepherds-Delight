package tech.jarno.shepherdsdelight.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

@Mod(value = ShepherdsDelight.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeShepherdsDelightClient {
    public NeoForgeShepherdsDelightClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new));
    }
}
