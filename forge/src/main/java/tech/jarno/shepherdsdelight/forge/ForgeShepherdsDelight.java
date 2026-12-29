package tech.jarno.shepherdsdelight.forge;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.forge.client.ForgeRenderers;

@Mod(ShepherdsDelight.MOD_ID)
public final class ForgeShepherdsDelight {
    public ForgeShepherdsDelight(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(event ->
                ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeRenderers.register(context.getModBusGroup());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, Identifier id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
