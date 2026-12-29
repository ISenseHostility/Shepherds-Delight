package tech.jarno.shepherdsdelight.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import tech.jarno.shepherdsdelight.ModContent;
import tech.jarno.shepherdsdelight.ModTags;
import tech.jarno.shepherdsdelight.food.FoodBonus;

/** Four slices in a dish. Works like the pies from Farmer's Delight: eat it where it stands, or cut slices off with a knife. */
public class FourSkiesPieBlock extends Block {
    public static final int SLICES = 4;
    public static final int SLICE_NUTRITION = 8;
    public static final float SLICE_SATURATION = 0.8F;

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** How many slices are gone. */
    public static final IntegerProperty BITES = IntegerProperty.create("bites", 0, SLICES - 1);

    /** For every number of bites, the shape for every direction in the order of {@link Direction#get2DDataValue()}. */
    private static final VoxelShape[][] SHAPES = new VoxelShape[SLICES][4];

    static {
        // The quarters, clockwise from the north east. The first one to go is the south east.
        VoxelShape[] quarters = {Block.box(8, 0, 2, 14, 4, 8), Block.box(8, 0, 8, 14, 4, 14), Block.box(2, 0, 8, 8, 4, 14), Block.box(2, 0, 2, 8, 4, 8)};
        int[][] left = {{0, 1, 2, 3}, {0, 2, 3}, {0, 3}, {0}};
        for (int bites = 0; bites < SLICES; bites++) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int turns = Math.floorMod(facing.get2DDataValue() - Direction.NORTH.get2DDataValue(), 4);
                VoxelShape shape = Shapes.empty();
                for (int quarter : left[bites]) {
                    shape = Shapes.or(shape, quarters[(quarter + turns) % 4]);
                }
                SHAPES[bites][facing.get2DDataValue()] = shape;
            }
        }
    }

    public FourSkiesPieBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BITES, 0));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModTags.KNIVES)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel serverLevel) {
            Block.popResource(level, pos, new ItemStack(ModContent.FOUR_SKIES_PIE_SLICE.get()));
            removeSlice(serverLevel, pos, state, player);
            level.playSound(null, pos, SoundEvents.PUMPKIN_CARVE, SoundSource.BLOCKS, 0.8F, 1.2F);
            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.canEat(false)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            player.getFoodData().eat(SLICE_NUTRITION, SLICE_SATURATION);
            FoodBonus.NOURISHMENT.apply(player);
            level.gameEvent(player, GameEvent.EAT, pos);
            removeSlice(serverLevel, pos, state, player);
            level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
        }
        return InteractionResult.SUCCESS;
    }

    private static void removeSlice(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        int bites = state.getValue(BITES) + 1;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 3, 0.1, 0.1, 0.1, 0.0);
        if (bites < SLICES) {
            level.setBlockAndUpdate(pos, state.setValue(BITES, bites));
        } else {
            level.removeBlock(pos, false);
            level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportRigidBlock(level, pos.below());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BITES);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(BITES)][state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return SLICES - state.getValue(BITES);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
