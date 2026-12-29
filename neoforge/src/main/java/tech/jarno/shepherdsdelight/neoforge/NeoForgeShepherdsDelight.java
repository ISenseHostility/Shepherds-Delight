package tech.jarno.shepherdsdelight.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;

@Mod(ShepherdsDelight.MOD_ID)
public final class NeoForgeShepherdsDelight {
    public NeoForgeShepherdsDelight(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, ResourceLocation id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
