package tech.jarno.shepherdsdelight.neoforge;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.shepherdsdelight.platform.Platform;

public final class NeoForgePlatform implements Platform {
    @Override
    public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
        return new BlockEntityType<>(factory::apply, Set.of(block));
    }

    @Override
    public CreativeModeTab.Builder creativeTab(Supplier<List<Item>> items) {
        return CreativeModeTab.builder().displayItems((parameters, output) -> items.get().forEach(output::accept));
    }
}
