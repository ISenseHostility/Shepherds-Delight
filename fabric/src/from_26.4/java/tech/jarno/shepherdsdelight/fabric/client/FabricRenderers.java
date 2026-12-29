package tech.jarno.shepherdsdelight.fabric.client;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

/** Minecraft 26.4 and later: block entity renderers are in a registry, under the id of their block entity. */
final class FabricRenderers {
    private FabricRenderers() {
    }

    static void register() {
        BlockEntityRendererProvider<WeatherRackBlockEntity, WeatherRackRenderer.State> provider = WeatherRackRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ShepherdsDelight.id("weather_rack"), provider);
    }
}
