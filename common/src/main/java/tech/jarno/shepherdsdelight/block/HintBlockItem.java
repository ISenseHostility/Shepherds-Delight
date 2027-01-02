package tech.jarno.shepherdsdelight.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A block with a hint in its tooltip: {@code tooltip.shepherdsdelight.<name>}. */
public class HintBlockItem extends BlockItem {
    private final String hint;

    public HintBlockItem(Block block, String name, Properties properties) {
        super(block, properties);
        this.hint = "tooltip.shepherdsdelight." + name;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(this.hint).withStyle(ChatFormatting.GRAY));
    }
}
