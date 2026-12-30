package tech.jarno.shepherdsdelight.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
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
        // JEI can build its pages during this same event, so the recipes have to be there before the other listeners run.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RecipesReceivedEvent event) -> ClientRecipes.set(event.getRecipeMap().byType(ModContent.WEATHERING.get())));
    }
}
