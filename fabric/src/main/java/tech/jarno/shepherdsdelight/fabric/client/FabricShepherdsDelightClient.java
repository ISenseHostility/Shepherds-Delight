package tech.jarno.shepherdsdelight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.WeatherRackRenderer;

public final class FabricShepherdsDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.WEATHER_RACK.get(), RenderType.cutout()); // The mesh has holes in it.
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.WEATHERVANE.get(), RenderType.cutout());
        BlockEntityRenderers.register(ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackRenderer::new);
    }
}
