package au.pgsparky.cabling;

import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;
import java.util.function.Supplier;

public class CeilingTileConduitBlock extends ConduitBlock implements CeilingBlock, SpecialBlockItemRequirement {
    private static final VoxelShape TILE = Block.box(0, 0, 0, 16, 2, 16);

    public static final double RAISE = 2;
    private final Supplier<? extends Item> conduitItem;

    public CeilingTileConduitBlock(Properties properties, boolean switched, Supplier<? extends Item> conduitItem) {
        super(properties, switched);
        this.conduitItem = conduitItem;
        registerDefaultState(defaultBlockState().setValue(CeilingTiles.LIGHT_TILE, false).setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CeilingTiles.LIGHT_TILE);
    }

    @Nullable
    public static Direction wallAbove(BlockGetter level, BlockPos tile) {
        BlockState state = level.getBlockState(tile.above());
        return state.getBlock() instanceof ConduitBlock && state.getValue(FACE).getAxis().isHorizontal() ? state.getValue(FACE) : null;
    }

    @Nullable
    public static Direction wallBelow(BlockGetter level, BlockPos tile) {
        BlockState state = level.getBlockState(tile.below());
        return state.getBlock() instanceof ConduitBlock && state.getValue(FACE).getAxis().isHorizontal() ? state.getValue(FACE) : null;
    }

    @Override
    protected boolean bendsInCorners() {
        return false;
    }

    @Override
    protected boolean dropsThroughTile(BlockState state) {
        return state.getValue(FACE) == Direction.DOWN;
    }

    @Override
    public double raise(BlockState state) {
        return state.getValue(FACE) == Direction.DOWN ? RAISE : 0;
    }

    @Override
    protected VoxelShape makeShape(BlockState state) {
        if (state.getValue(FACE) != Direction.DOWN)
            return Shapes.or(super.makeShape(state), TILE);

        VoxelShape shape = Shapes.or(pipeShape(state).move(0, RAISE / 16, 0), TILE);
        Direction drop = bendOf(state);
        return drop == null || drop.getAxis().isVertical() ? shape : Shapes.or(shape, dropShape(drop));
    }

    private static VoxelShape dropShape(Direction side) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double[] riser = positive ? new double[]{16 - PIPE_TO, 16 - PIPE_FROM} : new double[]{PIPE_FROM, PIPE_TO};
        double[] stub = positive ? new double[]{PIPE_MAX, 16 - PIPE_TO} : new double[]{PIPE_TO, PIPE_MIN};
        double top = RAISE + PIPE_TO;
        if (side.getAxis() == Direction.Axis.Z)
            return Shapes.or(Block.box(PIPE_MIN, 0, riser[0], PIPE_MAX, top, riser[1]),
                    Block.box(PIPE_MIN, RAISE + PIPE_FROM, stub[0], PIPE_MAX, top, stub[1]));
        return Shapes.or(Block.box(riser[0], 0, PIPE_MIN, riser[1], top, PIPE_MAX),
                Block.box(stub[0], RAISE + PIPE_FROM, PIPE_MIN, stub[1], top, PIPE_MAX));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return CeilingTiles.removeAttachment(context, new ItemStack(conduitItem.get()), state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(conduitItem.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state), new ItemStack(conduitItem.get())));
    }
}
