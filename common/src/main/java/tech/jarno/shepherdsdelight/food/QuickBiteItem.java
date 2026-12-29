package tech.jarno.shepherdsdelight.food;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A food that's gone in a bite: half a second, faster than anything {@code FoodProperties} allows. */
public class QuickBiteItem extends Item {
    private static final int EATING_TICKS = 10;

    public QuickBiteItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return EATING_TICKS;
    }
}
