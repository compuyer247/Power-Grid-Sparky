package au.pgsparky.block;

import com.google.common.collect.ImmutableMap;
import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.registry.ModBlockEntities;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public abstract class FluorescentFixtureBlock extends HorizontalAxisElectricBlock implements IBE<FluorescentFixtureBlockEntity>, IAcceptCord {
    public static final BooleanProperty LINK_NEG = BooleanProperty.create("link_neg");

    public static final BooleanProperty LINK_POS = BooleanProperty.create("link_pos");

    public static final EnumProperty<LampState> LAMP_A = EnumProperty.create("lamp_a", LampState.class);

    public static final EnumProperty<LampState> LAMP_B = EnumProperty.create("lamp_b", LampState.class);

    private final Map<BlockState, VoxelShape> shapes;

    protected FluorescentFixtureBlock(Properties properties) {
        super(properties.noOcclusion().lightLevel(state ->
                Math.max(state.getValue(LAMP_A).lightLevel(), state.getValue(LAMP_B).lightLevel())));
        registerDefaultState(stateDefinition.any()
                .setValue(HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(LINK_NEG, false)
                .setValue(LINK_POS, false)
                .setValue(LAMP_A, LampState.EMPTY)
                .setValue(LAMP_B, LampState.EMPTY));

        var builder = ImmutableMap.<BlockState, VoxelShape>builder();

        Map<List<Object>, VoxelShape> made = new HashMap<>();
        for (BlockState state : stateDefinition.getPossibleStates()) {
            Direction.Axis axis = state.getValue(HORIZONTAL_AXIS);
            boolean neg = state.getValue(LINK_NEG), pos = state.getValue(LINK_POS);
            builder.put(state, made.computeIfAbsent(List.of(axis, neg, pos, TubeMount.of(state)), key -> TubeMount.of(state).onWall()
                    ? TubeMount.rotate(state, createShape(Direction.Axis.Z, neg, pos)) : createShape(axis, neg, pos)));
        }
        shapes = builder.build();
    }

    protected abstract VoxelShape createShape(Direction.Axis axis, boolean linkNeg, boolean linkPos);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LINK_NEG, LINK_POS, LAMP_A, LAMP_B);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    public static LampState lamp(BlockState state, int index) {
        return state.getValue(index == 0 ? LAMP_A : LAMP_B);
    }

    public boolean canLink(BlockState self, BlockState other) {
        return TubeMount.sameRun(self, other);
    }

    public BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        Direction negative = Direction.fromAxisAndDirection(TubeMount.runAxis(state), Direction.AxisDirection.NEGATIVE);
        return state
                .setValue(LINK_NEG, canLink(state, level.getBlockState(pos.relative(negative))))
                .setValue(LINK_POS, canLink(state, level.getBlockState(pos.relative(negative.getOpposite()))));
    }

    public BlockState alignToNeighbours(BlockState state, BlockGetter level, BlockPos pos) {
        Direction.Axis axis = state.getValue(HORIZONTAL_AXIS);
        if (continuesRun(axis, level, pos))
            return state;
        Direction.Axis other = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        if (continuesRun(other, level, pos))
            return state.setValue(HORIZONTAL_AXIS, other);
        return state;
    }

    private boolean continuesRun(Direction.Axis axis, BlockGetter level, BlockPos pos) {
        for (Direction.AxisDirection sign : Direction.AxisDirection.values()) {
            BlockState neighbour = level.getBlockState(pos.relative(Direction.fromAxisAndDirection(axis, sign)));
            if (neighbour.is(this) && !TubeMount.of(neighbour).onWall() && neighbour.getValue(HORIZONTAL_AXIS) == axis)
                return true;
        }
        return false;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null)
            return null;
        state = state.setValue(LAMP_A, LampState.EMPTY).setValue(LAMP_B, LampState.EMPTY);

        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState against = level.getBlockState(pos.relative(face.getOpposite()));
        Player player = context.getPlayer();
        boolean sneaking = player != null && player.isShiftKeyDown();

        if (state.hasProperty(TubeMount.PROPERTY)) {
            BlockState wall = TubeMount.forWall(state, context);
            if (wall != null)
                return withLinks(wall, level, pos);
        }
        if (face.getAxis().isHorizontal() && against.is(this) && against.getValue(HORIZONTAL_AXIS) == face.getAxis()) {
            state = state.setValue(HORIZONTAL_AXIS, face.getAxis());
        } else if (!sneaking) {
            state = alignToNeighbours(state, level, pos);
        }
        return withLinks(state, level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis() == TubeMount.runAxis(state)) {
            var property = direction.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? LINK_NEG : LINK_POS;
            state = state.setValue(property, canLink(state, neighbour));
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return turn(state, rotation::rotate);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return turn(state, mirror::mirror);
    }

    private static BlockState turn(BlockState state, UnaryOperator<Direction> turn) {
        Direction negative = Direction.fromAxisAndDirection(TubeMount.runAxis(state), Direction.AxisDirection.NEGATIVE);
        Direction turned = turn.apply(negative);
        TubeMount mount = TubeMount.of(state);
        BlockState result = mount.onWall() ? TubeMount.onWall(state, turn.apply(TubeMount.back(state)), mount.upright())
                : state.setValue(HORIZONTAL_AXIS, turned.getAxis());
        return turned.getAxisDirection() == Direction.AxisDirection.POSITIVE ? swapLinks(result) : result;
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        if (TubeMount.of(state).onWall())
            return TubeMount.turned(state).setValue(LINK_NEG, false).setValue(LINK_POS, false);
        return super.getRotatedBlockState(state, targetedFace);
    }

    private static BlockState swapLinks(BlockState state) {
        return state.setValue(LINK_NEG, state.getValue(LINK_POS)).setValue(LINK_POS, state.getValue(LINK_NEG));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || stack.getItem() instanceof FluorescentTubeItem) {
            return onBlockEntityUse(level, pos, be -> be.replaceTube(player, hand, stack)
                    ? InteractionResult.sidedSuccess(level.isClientSide)
                    : InteractionResult.FAIL);
        }
        if (stack.getItem() instanceof ILightBulb) {
            if (level.isClientSide)
                player.displayClientMessage(Component.translatable("message.pgsparky.needs_tube"), true);
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide)
            withBlockEntityDo(context.getLevel(), context.getClickedPos(), be -> be.ejectTube(context.getPlayer()));
        return super.onSneakWrenched(state, context);
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public Class<FluorescentFixtureBlockEntity> getBlockEntityClass() {
        return FluorescentFixtureBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FluorescentFixtureBlockEntity> getBlockEntityType() {
        return ModBlockEntities.FIXTURE.get();
    }
}
