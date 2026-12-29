package tech.jarno.shepherdsdelight.fabric.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.client.ClientRecipes;

public final class FabricShepherdsDelightClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricRenderers.register();
        ClientRecipeSynchronizedEvent.EVENT.register((minecraft, recipes) -> ClientRecipes.set(recipes.getAllOfType(ModContent.WEATHERING.get())));
    }
}
