package tech.jarno.shepherdsdelight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.Identifier;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ShepherdsDelight;
import tech.jarno.shepherdsdelight.client.ClientRecipes;

public final class FabricShepherdsDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricRenderers.register();
        // JEI can build its pages during this same event, so the recipes have to be there before the other listeners run.
        Identifier early = ShepherdsDelight.id("early");
        ClientRecipeSynchronizedEvent.EVENT.addPhaseOrdering(early, Event.DEFAULT_PHASE);
        ClientRecipeSynchronizedEvent.EVENT.register(early, (minecraft, recipes) -> ClientRecipes.set(recipes.getAllOfType(ModContent.WEATHERING.get())));
    }
}
