package tech.jarno.shepherdsdelight;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The vanilla calls that differ between the Minecraft versions this branch builds for. */
public final class Vanilla {
    private Vanilla() {
    }

    /** Puts an item in the player's inventory, or drops it if that's full. Only for the server. */
    public static void give(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }
}
