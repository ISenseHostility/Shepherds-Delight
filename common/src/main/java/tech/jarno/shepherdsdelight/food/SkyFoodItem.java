package tech.jarno.shepherdsdelight.food;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A food with a bonus, which the tooltip shows. */
public class SkyFoodItem extends Item {
    private final FoodBonus bonus;

    public SkyFoodItem(Properties properties, FoodBonus bonus) {
        super(properties);
        this.bonus = bonus;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        if (!level.isClientSide()) {
            this.bonus.apply(eater);
        }
        return super.finishUsingItem(stack, level, eater);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(this.bonus.describe(context.tickRate()));
    }
}
