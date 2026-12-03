package au.pgsparky.cabling;

import com.google.common.collect.ImmutableMap;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;

import java.util.Map;

public class ConduitBlock extends ElectricBlock implements IBE<ConduitBlockEntity> {
    public static final DirectionProperty FACE = DirectionProperty.create("face");

    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;

    public static final BooleanProperty CORD = BooleanProperty.create("cord");

    static final double PIPE_FROM = 0.25, PIPE_TO = 2.25, PIPE_MIN = 7, PIPE_MAX = 9;

    public static final int LIVE = 0, NEUTRAL = 1, SWITCHED = 2;

    private final Map<BlockState, VoxelShape> shapes;

    private final boolean switched;

    public ConduitBlock(Properties properties) {
        this(properties, false);
    }

    public ConduitBlock(Properties properties, boolean switched) {
        super(properties);
        this.switched = switched;
        BlockState state = stateDefinition.any().setValue(FACE, Direction.DOWN).setValue(AXIS, Direction.Axis.Z).setValue(CORD, false);
        for (Direction d : Direction.values())
            state = state.setValue(arm(d), false);
        registerDefaultState(state.setValue(arm(Direction.NORTH), true).setValue(arm(Direction.SOUTH), true));

        var builder = ImmutableMap.<BlockState, VoxelShape>builder();
        Map<String, VoxelShape> made = new java.util.HashMap<>();
        for (BlockState s : stateDefinition.getPossibleStates())
            builder.put(s, made.computeIfAbsent(shapeKey(s), k -> makeShape(s)));
        shapes = builder.build();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, AXIS, CORD, PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST, PipeBlock.UP, PipeBlock.DOWN);
    }

    public boolean isSwitched() {
        return switched;
    }

    public boolean alwaysElectric() {
        return false;
    }

    public boolean keepsLinks() {
        return switched;
    }

    public static boolean sameKind(BlockState a, BlockState b) {
        return a.getBlock() instanceof ConduitBlock ca && b.getBlock() instanceof ConduitBlock cb
                && ca.isSwitched() == cb.isSwitched();
    }

    public static boolean isSwitched(BlockState state) {
        return state.getBlock() instanceof ConduitBlock c && c.isSwitched();
    }

    public static BooleanProperty arm(Direction direction) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
    }

    protected static VoxelShape box(Direction face, double[] x, double[] y, double[] z) {
        double[][] r = {x, y, z};
        int f = face.getAxis().ordinal();
        if (face.getAxisDirection() == Direction.AxisDirection.POSITIVE)
            r[f] = new double[]{16 - r[f][1], 16 - r[f][0]};
        return Block.box(r[0][0], r[1][0], r[2][0], r[0][1], r[1][1], r[2][1]);
    }

    protected static double[] across(Direction.Axis axis, Direction face, double min, double max, double from, double to) {
        return axis == face.getAxis() ? new double[]{from, to} : new double[]{min, max};
    }

    protected String shapeKey(BlockState state) {
        StringBuilder key = new StringBuilder(state.getValue(FACE).getSerializedName());
        for (Direction d : Direction.values())
            key.append(state.getValue(arm(d)) ? '1' : '0');
        return key.append(state.getValue(AXIS).getSerializedName()).toString();
    }

    protected VoxelShape makeShape(BlockState state) {
        VoxelShape shape = pipeShape(state);
        Direction bend = bendOf(state);
        return bend == null ? shape : Shapes.or(shape, cornerShape(state.getValue(FACE), bend));
    }

    private static VoxelShape cornerShape(Direction face, Direction side) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double[][] stub = new double[3][], riser = new double[3][];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int i = axis.ordinal();
            if (axis == side.getAxis()) {
                stub[i] = positive ? new double[]{PIPE_MAX, 16 - PIPE_TO} : new double[]{PIPE_TO, PIPE_MIN};
                riser[i] = positive ? new double[]{16 - PIPE_TO, 16 - PIPE_FROM} : new double[]{PIPE_FROM, PIPE_TO};
            } else {
                stub[i] = across(axis, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, PIPE_TO);
                riser[i] = across(axis, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, 16);
            }
        }
        return Shapes.or(box(face, stub[0], stub[1], stub[2]), box(face, riser[0], riser[1], riser[2]));
    }

    protected static VoxelShape pipeShape(BlockState state) {
        Direction face = state.getValue(FACE);
        int arms = 0;
        VoxelShape shape = box(face,
                across(Direction.Axis.X, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, PIPE_TO),
                across(Direction.Axis.Y, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, PIPE_TO),
                across(Direction.Axis.Z, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, PIPE_TO));
        for (Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis() || !state.getValue(arm(d)))
                continue;
            arms++;
            double[][] r = new double[3][];
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis == d.getAxis())
                    r[axis.ordinal()] = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? new double[]{PIPE_MAX, 16} : new double[]{0, PIPE_MIN};
                else
                    r[axis.ordinal()] = across(axis, face, PIPE_MIN, PIPE_MAX, PIPE_FROM, PIPE_TO);
            }
            shape = Shapes.or(shape, box(face, r[0], r[1], r[2]));
        }
        if (arms >= 3)
            shape = Shapes.or(shape, box(face,
                    across(Direction.Axis.X, face, 5.5, 10.5, PIPE_FROM, 2.75),
                    across(Direction.Axis.Y, face, 5.5, 10.5, PIPE_FROM, 2.75),
                    across(Direction.Axis.Z, face, 5.5, 10.5, PIPE_FROM, 2.75)));
        return shape;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace().getOpposite();
        Direction.Axis axis = face.getAxis().isVertical() ? ctx.getHorizontalDirection().getAxis() : Direction.Axis.Y;
        BlockState state = defaultBlockState().setValue(FACE, face).setValue(AXIS, axis);
        return withArms(state, ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return withArms(state, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CORD) || alwaysElectric() ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !state.getValue(CORD) || !player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (player.isShiftKeyDown())
                ConduitCords.unthread(level, pos, state, player);
            else if (!ConduitCords.unplug(level, pos, player, hit.getLocation()))
                player.displayClientMessage(Component.translatable("pgsparky.conduit.message.has_cord").withStyle(ChatFormatting.GRAY), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && state.getValue(CORD) && !newState.is(this)) {
            ItemStack cord = ConduitCords.lengthRemoved(level, pos, state);
            if (!cord.isEmpty())
                Block.popResource(level, pos, cord);
        }
        super.onRemove(state, level, pos, newState, moved);

        if (newState.is(this) && state.getValue(CORD) && !newState.getValue(CORD) && !alwaysElectric()) {
            if (level.getBlockEntity(pos) instanceof SmartBlockEntity sbe)
                sbe.destroy();
            level.removeBlockEntity(pos);
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public Class<ConduitBlockEntity> getBlockEntityClass() {
        return ConduitBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ConduitBlockEntity> getBlockEntityType() {
        return CablingRegistry.CONDUIT_BE.get();
    }

    protected boolean joins(BlockState self, Direction d, BlockState other) {
        if (other.getBlock() instanceof ConduitBlock)
            return connects(self, d, other);
        return other.getBlock() instanceof ElectricBlock;
    }

    protected boolean bendsInCorners() {
        return true;
    }

    protected boolean dropsThroughTile(BlockState state) {
        return false;
    }

    public double raise(BlockState state) {
        return 0;
    }

    public static boolean connects(BlockState self, Direction d, BlockState other) {
        if (!(self.getBlock() instanceof ConduitBlock a) || !(other.getBlock() instanceof ConduitBlock b))
            return false;
        Direction faceA = self.getValue(FACE), faceB = other.getValue(FACE);
        if (d.getAxis() != faceA.getAxis()) {
            if (faceB == faceA)
                return true;
            if (faceB == d)
                return a.bendsInCorners() && b.bendsInCorners();
            return d == Direction.UP && faceA.getAxis().isHorizontal() && b.dropsThroughTile(other);
        }
        if (d == faceA.getOpposite())
            return faceB.getAxis() != faceA.getAxis() && a.bendsInCorners() && b.bendsInCorners();
        return d == Direction.DOWN && a.dropsThroughTile(self) && faceB.getAxis().isHorizontal();
    }

    @Nullable
    public static Direction bendOf(BlockState state) {
        if (!(state.getBlock() instanceof ConduitBlock))
            return null;
        Direction face = state.getValue(FACE);
        if (!state.getValue(arm(face)))
            return null;
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == face.getAxis())
            return null;
        return Direction.fromAxisAndDirection(axis, state.getValue(arm(face.getOpposite()))
                ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
    }

    public static BlockState withBend(BlockState state, @Nullable Direction bend) {
        Direction face = state.getValue(FACE);
        if (bend == null || bend.getAxis() == face.getAxis())
            return state.setValue(arm(face), false).setValue(arm(face.getOpposite()), false);
        return state.setValue(arm(face), true)
                .setValue(arm(face.getOpposite()), bend.getAxisDirection() == Direction.AxisDirection.POSITIVE)
                .setValue(AXIS, bend.getAxis());
    }

    @Nullable
    protected Direction findBend(BlockGetter level, BlockPos pos, BlockState state) {
        Direction face = state.getValue(FACE);
        if (bendsInCorners()) {
            BlockState front = level.getBlockState(pos.relative(face.getOpposite()));
            if (connects(state, face.getOpposite(), front))
                return front.getValue(FACE);
        }
        if (dropsThroughTile(state)) {
            BlockState below = level.getBlockState(pos.below());
            if (connects(state, Direction.DOWN, below))
                return below.getValue(FACE);
        }
        return null;
    }

    public BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
        Direction face = state.getValue(FACE);
        Direction bend = findBend(level, pos, state);
        boolean[] arms = new boolean[6];
        int count = bend == null ? 0 : 1;
        for (Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis())
                continue;
            if (joins(state, d, level.getBlockState(pos.relative(d)))) {
                arms[d.ordinal()] = true;
                count++;
            }
        }
        if (count == 0) {
            Direction.Axis axis = state.getValue(AXIS);
            if (axis == face.getAxis())
                axis = face.getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
            arms[Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE).ordinal()] = true;
            arms[Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE).ordinal()] = true;
        } else if (count == 1 && bend == null) {
            for (Direction d : Direction.values())
                if (arms[d.ordinal()]) {
                    arms[d.getOpposite().ordinal()] = true;
                    break;
                }
        }
        for (Direction d : Direction.values())
            state = state.setValue(arm(d), arms[d.ordinal()]);
        return withBend(state, bend);
    }
}
