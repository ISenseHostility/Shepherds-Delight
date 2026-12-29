package tech.jarno.shepherdsdelight.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.client.ClientRecipes;

@Mod(value = ShepherdsDelight.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeShepherdsDelightClient {
    public NeoForgeShepherdsDelightClient(IEventBus modBus) {
        NeoForgeRenderers.register(modBus);
        NeoForge.EVENT_BUS.addListener((RecipesReceivedEvent event) -> ClientRecipes.set(event.getRecipeMap().byType(ModContent.WEATHERING.get())));
    }
}
