package au.pgsparky.cabling;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ConduitEndBlock extends ConduitBlock {
    public static final DirectionProperty END = DirectionProperty.create("end");

    public static final BooleanProperty DOUBLE = BooleanProperty.create("double");

    static final double FIT_MIN = 6, FIT_MAX = 10, FIT_OUT = 3, FIT_DEPTH = 3;

    public ConduitEndBlock(Properties properties) {
        this(properties, false);
    }

    public ConduitEndBlock(Properties properties, boolean switched) {
        super(properties, switched);
        registerDefaultState(defaultBlockState().setValue(END, Direction.NORTH).setValue(DOUBLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(END, DOUBLE);
    }

    @Override
    public boolean keepsLinks() {
        return true;
    }

    @Override
    protected boolean bendsInCorners() {
        return false;
    }

    public static List<Direction> fittedSides(BlockState state) {
        if (!(state.getBlock() instanceof ConduitEndBlock))
            return List.of();
        Direction end = state.getValue(END);
        if (end.getAxis() == state.getValue(FACE).getAxis())
            return List.of();
        return state.getValue(DOUBLE) ? List.of(end, end.getOpposite()) : List.of(end);
    }

    private static VoxelShape fitting(Direction face, Direction side) {
        double[][] r = new double[3][];
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == side.getAxis())
                r[axis.ordinal()] = side.getAxisDirection() == Direction.AxisDirection.POSITIVE
                        ? new double[]{16 - FIT_DEPTH, 16} : new double[]{0, FIT_DEPTH};
            else
                r[axis.ordinal()] = across(axis, face, FIT_MIN, FIT_MAX, 0, FIT_OUT);
        }
        return box(face, r[0], r[1], r[2]);
    }

    @Override
    protected String shapeKey(BlockState state) {
        return super.shapeKey(state) + state.getValue(END).getSerializedName() + (state.getValue(DOUBLE) ? "2" : "1");
    }

    @Override
    protected VoxelShape makeShape(BlockState state) {
        VoxelShape shape = super.makeShape(state);
        Direction face = state.getValue(FACE);
        for (Direction side : fittedSides(state))
            shape = Shapes.or(shape, fitting(face, side));
        return shape;
    }

    private static List<Direction> deviceSides(BlockGetter level, BlockPos pos, Direction face) {
        List<Direction> sides = new ArrayList<>(2);
        for (Direction d : Direction.values())
            if (d.getAxis() != face.getAxis() && ConduitEnds.isDevice(level.getBlockState(pos.relative(d))))
                sides.add(d);
        return sides;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        if (state == null)
            return null;
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction face = state.getValue(FACE);
        Direction end = null;
        boolean both = false;
        List<Direction> devices = deviceSides(level, pos, face);
        if (!devices.isEmpty()) {
            end = devices.get(0);
            both = devices.contains(end.getOpposite());
        } else {
            Direction run = null;
            int runs = 0;
            for (Direction d : Direction.values()) {
                if (d.getAxis() == face.getAxis())
                    continue;
                BlockState other = level.getBlockState(pos.relative(d));
                if (other.getBlock() instanceof ConduitBlock && other.getValue(FACE) == face) {
                    run = d;
                    runs++;
                }
            }
            if (runs == 1)
                end = run.getOpposite();
        }
        if (end == null)
            for (Direction d : ctx.getNearestLookingDirections())
                if (d.getAxis() != face.getAxis()) {
                    end = d;
                    break;
                }
        if (end == null)
            return state;
        return withArms(state.setValue(END, end).setValue(DOUBLE, both), level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction face = state.getValue(FACE);
        if (direction.getAxis() != face.getAxis() && !state.getValue(DOUBLE)
                && !ConduitEnds.isDevice(level.getBlockState(pos.relative(state.getValue(END))))) {
            List<Direction> devices = deviceSides(level, pos, face);
            if (devices.size() == 1)
                state = state.setValue(END, devices.get(0));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
        Direction face = state.getValue(FACE);
        List<Direction> fitted = fittedSides(state);
        if (fitted.isEmpty())
            return super.withArms(state, level, pos);
        boolean[] arms = new boolean[6];
        int count = 0;
        for (Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis())
                continue;
            if (fitted.contains(d) || joins(state, d, level.getBlockState(pos.relative(d)))) {
                arms[d.ordinal()] = true;
                count++;
            }
        }

        if (count == 1)
            arms[fitted.get(0).getOpposite().ordinal()] = true;
        for (Direction d : Direction.values())
            state = state.setValue(arm(d), arms[d.ordinal()]);
        return state;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (fittedSides(state).isEmpty())
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            boolean both = !state.getValue(DOUBLE);
            level.setBlock(pos, withArms(state.setValue(DOUBLE, both), level, pos), Block.UPDATE_ALL);
            IWrenchable.playRotateSound(level, pos);
            Player player = context.getPlayer();
            if (player != null)
                player.displayClientMessage(Component.translatable(both ? "pgsparky.conduit_end.message.double"
                        : "pgsparky.conduit_end.message.single").withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.SUCCESS;
    }
}
