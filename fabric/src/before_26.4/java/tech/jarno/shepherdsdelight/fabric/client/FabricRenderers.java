package tech.jarno.shepherdsdelight.fabric.client;

import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

final class FabricRenderers {
    private FabricRenderers() {
    }

    static void register() {
        BlockEntityRendererRegistry.register(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new);
    }
}
