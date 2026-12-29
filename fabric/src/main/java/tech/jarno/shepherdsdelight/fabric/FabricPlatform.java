package tech.jarno.shepherdsdelight.fabric;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import tech.jarno.shepherdsdelight.platform.Platform;

public final class FabricPlatform implements Platform {
    @Override
    public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
        return FabricBlockEntityTypeBuilder.<T>create(factory::apply, block).build();
    }

    @Override
    public CreativeModeTab.Builder creativeTab(Supplier<List<Item>> items) {
        return FabricCreativeModeTab.builder().displayItems((parameters, output) -> items.get().forEach(output::accept));
    }
}
