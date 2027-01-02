package tech.jarno.shepherdsdelight.block;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** A block with a hint in its tooltip: {@code tooltip.shepherdsdelight.<name>}. */
public class HintBlockItem extends BlockItem {
    private final String hint;

    public HintBlockItem(Block block, String name, Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
        this.hint = "tooltip.shepherdsdelight." + name;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable(this.hint).withStyle(ChatFormatting.GRAY));
    }
}
