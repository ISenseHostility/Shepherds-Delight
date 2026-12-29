package tech.jarno.shepherdsdelight.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;

@Mod(ShepherdsDelight.MOD_ID)
public final class NeoForgeShepherdsDelight {
    public NeoForgeShepherdsDelight(IEventBus modBus) {
        modBus.addListener((RegisterEvent event) -> ModContent.register(event.getRegistryKey(), (id, value) -> register(event, id, value)));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.sendRecipes(ModContent.WEATHERING.get())); // For JEI
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(RegisterEvent event, Identifier id, Object value) {
        event.register((ResourceKey<? extends Registry<T>>) event.getRegistryKey(), id, () -> (T) value);
    }
}
