package tech.jarno.shepherdsdelight.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.Vanilla;
import tech.jarno.shepherdsdelight.Weather;

public class WeatherRackBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 8, 0, 16, 10, 16),
            Block.box(1, 0, 1, 3, 8, 3),
            Block.box(13, 0, 1, 15, 8, 3),
            Block.box(1, 0, 13, 3, 8, 15),
            Block.box(13, 0, 13, 15, 8, 15));

    public WeatherRackBlock(Properties properties) {
        super(properties);
    }

    /** Places the held food, if any weather does something to it. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof WeatherRackBlockEntity rack) || !rack.hasRoom()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            // The client doesn't know the recipes, so it leaves everything to the server, which also swings the hand.
            return InteractionResult.CONSUME;
        }
        if (!rack.canPlace(serverLevel, stack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        rack.place(serverLevel, stack.consumeAndReturn(1, player));
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 0.9F);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Otherwise takes food back. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WeatherRackBlockEntity rack) || rack.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel) {
            rack.collect().forEach(stack -> Vanilla.give(player, stack));
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 1.4F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** One for each piece of food that's done. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof WeatherRackBlockEntity rack ? rack.countFinished() : 0;
    }

    /** The food drops by itself, because the rack is a container. This is for comparators. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    /** Shows which food is being weathered right now. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0 || !(level.getBlockEntity(pos) instanceof WeatherRackBlockEntity rack) || rack.isEmpty()) {
            return;
        }
        Weather weather = Weather.at(level, pos);
        if (weather == null) {
            return;
        }

        ParticleOptions particle = switch (weather) {
            case SUN -> ParticleTypes.WAX_ON;
            case RAIN -> ParticleTypes.SPLASH;
            case SNOW -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
        };
        for (int slot = 0; slot < WeatherRackBlockEntity.SLOTS; slot++) {
            if (rack.isWeathering(slot, weather)) {
                Vec3 at = Vec3.atLowerCornerOf(pos).add(WeatherRackBlockEntity.slotOffset(slot));
                level.addParticle(particle,
                        at.x + (random.nextDouble() - 0.5) * 0.3, at.y + 0.1, at.z + (random.nextDouble() - 0.5) * 0.3,
                        0.0, 0.02, 0.0);
            }
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModContent.WEATHER_RACK_ENTITY.get(), WeatherRackBlockEntity::serverTick);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WeatherRackBlockEntity(pos, state);
    }

    /** Minecraft 26.4 has no block codecs anymore, hence no {@code @Override}. Before that, only data generators ask for it. */
    protected MapCodec<WeatherRackBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
