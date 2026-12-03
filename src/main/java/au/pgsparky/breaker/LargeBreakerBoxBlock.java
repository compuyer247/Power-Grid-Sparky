package au.pgsparky.breaker;

import au.pgsparky.switchboard.SwitchboardSide;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class LargeBreakerBoxBlock extends BreakerBoxBlock {
    public static final EnumProperty<SwitchboardSide> SIDE = EnumProperty.create("side", SwitchboardSide.class);

    private static final TerminalBoundingBox[] LEFT_TERMINALS = terminals(BreakerLayout.LARGE, 0);
    private static final TerminalBoundingBox[] RIGHT_TERMINALS = terminals(BreakerLayout.LARGE, 1);
    private static final VoxelShaper LEFT_SHAPE = shaper(BreakerLayout.LARGE, 0);
    private static final VoxelShaper RIGHT_SHAPE = shaper(BreakerLayout.LARGE, 1);

    public LargeBreakerBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SIDE, SwitchboardSide.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SIDE);
    }

    @Override
    public BreakerLayout layout() {
        return BreakerLayout.LARGE;
    }

    @Override
    public int blockIndex(BlockState state) {
        return state.getValue(SIDE) == SwitchboardSide.LEFT ? 0 : 1;
    }

    @Override
    public BlockPos mainPos(BlockState state, BlockPos pos) {
        if (state.getValue(SIDE) == SwitchboardSide.LEFT)
            return pos;
        return pos.relative(rightOf(state.getValue(HORIZONTAL_FACING)).getOpposite());
    }

    @Override
    protected TerminalBoundingBox[] terminalsFor(BlockState state) {
        return state.getValue(SIDE) == SwitchboardSide.LEFT ? LEFT_TERMINALS : RIGHT_TERMINALS;
    }

    @Override
    protected VoxelShaper shapeFor(BlockState state) {
        return state.getValue(SIDE) == SwitchboardSide.LEFT ? LEFT_SHAPE : RIGHT_SHAPE;
    }

    private boolean isPart(BlockState state, Direction facing, SwitchboardSide side) {
        return state.is(this) && state.getValue(HORIZONTAL_FACING) == facing && state.getValue(SIDE) == side;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = placementFacing(ctx);
        Direction right = rightOf(facing);
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();

        for (SwitchboardSide side : SwitchboardSide.values()) {
            BlockPos other = pos.relative(side == SwitchboardSide.LEFT ? right : right.getOpposite());
            if (level.getBlockState(other).canBeReplaced(ctx))
                return defaultBlockState().setValue(HORIZONTAL_FACING, facing).setValue(SIDE, side);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        SwitchboardSide side = state.getValue(SIDE);
        BlockPos other = pos.relative(side.towardsOther(state.getValue(HORIZONTAL_FACING)));
        level.setBlock(other, state.setValue(SIDE, side.opposite()), Block.UPDATE_ALL);
        BlockPos main = mainPos(state, pos);
        super.setPlacedBy(level, main, level.getBlockState(main), placer, stack);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        SwitchboardSide side = state.getValue(SIDE);
        if (direction == side.towardsOther(facing) && !isPart(neighborState, facing, side.opposite()))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(SIDE) == SwitchboardSide.RIGHT) {
            BlockPos left = mainPos(state, pos);
            BlockState leftState = level.getBlockState(left);
            if (leftState.is(this)) {
                level.setBlock(left, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, left, Block.getId(leftState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void removeWithoutDrops(Level level, BlockState state, BlockPos pos) {
        BlockPos left = mainPos(state, pos);
        if (level.getBlockState(left).is(this))
            level.setBlock(left, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        if (level.getBlockState(pos).is(this))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(SIDE) == SwitchboardSide.LEFT
                ? super.newBlockEntity(pos, state)
                : BreakerRegistry.BREAKER_BOX_PROXY_BE.get().create(pos, state);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? mirrored : mirrored.setValue(SIDE, state.getValue(SIDE).opposite());
    }
}
