package au.pgsparky.cabling;

import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class CableTrayBlock extends Block {
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;

    private final Map<BlockState, VoxelShape> shapes;

    public CableTrayBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(HALF, Half.BOTTOM).setValue(AXIS, Direction.Axis.Z)
                .setValue(NORTH, true).setValue(SOUTH, true).setValue(EAST, false).setValue(WEST, false));
        var builder = ImmutableMap.<BlockState, VoxelShape>builder();
        for (BlockState state : stateDefinition.getPossibleStates())
            builder.put(state, makeShape(state));
        shapes = builder.build();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, AXIS, NORTH, EAST, SOUTH, WEST);
    }

    public static BooleanProperty arm(Direction direction) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
    }

    private static VoxelShape makeShape(BlockState state) {
        double y = state.getValue(HALF) == Half.TOP ? 11 : 0;
        VoxelShape shape = box(3, y + 0.5, 3, 13, y + 3, 13);
        if (state.getValue(NORTH))
            shape = Shapes.or(shape, box(3, y + 0.5, 0, 13, y + 3, 3));
        if (state.getValue(SOUTH))
            shape = Shapes.or(shape, box(3, y + 0.5, 13, 13, y + 3, 16));
        if (state.getValue(WEST))
            shape = Shapes.or(shape, box(0, y + 0.5, 3, 3, y + 3, 13));
        if (state.getValue(EAST))
            shape = Shapes.or(shape, box(13, y + 0.5, 3, 16, y + 3, 13));
        return shape;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        double hitY = ctx.getClickLocation().y - ctx.getClickedPos().getY();
        Half half = face == Direction.DOWN || (face != Direction.UP && hitY > 0.5) ? Half.TOP : Half.BOTTOM;
        BlockState state = defaultBlockState().setValue(HALF, half).setValue(AXIS, ctx.getHorizontalDirection().getAxis());
        return withArms(state, ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal())
            return withArms(state, level, pos);
        return state;
    }

    private boolean joins(BlockState self, BlockState other) {
        return other.is(this) && other.getValue(HALF) == self.getValue(HALF);
    }

    public BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
        boolean[] arms = new boolean[4];
        int count = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (joins(state, level.getBlockState(pos.relative(d)))) {
                arms[d.get2DDataValue()] = true;
                count++;
            }
        }
        if (count == 0) {
            Direction.Axis axis = state.getValue(AXIS);
            arms[Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE).get2DDataValue()] = true;
            arms[Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE).get2DDataValue()] = true;
        } else if (count == 1) {
            for (Direction d : Direction.Plane.HORIZONTAL)
                if (arms[d.get2DDataValue()]) {
                    arms[d.getOpposite().get2DDataValue()] = true;
                    break;
                }
        }
        for (Direction d : Direction.Plane.HORIZONTAL)
            state = state.setValue(arm(d), arms[d.get2DDataValue()]);
        return state;
    }
}
