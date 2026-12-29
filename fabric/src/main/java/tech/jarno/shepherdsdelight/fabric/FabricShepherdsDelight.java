package tech.jarno.shepherdsdelight.fabric;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import tech.jarno.shepherdsdelight.ModContent;

public final class FabricShepherdsDelight implements ModInitializer {
    @Override
    public void onInitialize() {
        for (ResourceKey<? extends Registry<?>> key : ModContent.registries()) {
            register(key);
        }
    }

    @SuppressWarnings("unchecked")
    private static void register(ResourceKey<? extends Registry<?>> key) {
        Registry<Object> registry = (Registry<Object>) BuiltInRegistries.REGISTRY.get(key.location());
        ModContent.register(key, (id, value) -> Registry.register(registry, id, value));
    }
}
