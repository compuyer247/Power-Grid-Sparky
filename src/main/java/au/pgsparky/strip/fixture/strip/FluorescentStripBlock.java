package au.pgsparky.strip.fixture.strip;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.block.IProjectsLight;
import au.pgsparky.block.LampState;
import au.pgsparky.block.TubeMount;
import au.pgsparky.strip.fixture.StripLamp;
import au.pgsparky.strip.fixture.StripRuns;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public class FluorescentStripBlock extends HorizontalAxisElectricBlock implements IAcceptConnector, IBE<FluorescentStripBlockEntity>, IProjectsLight {
    private static final VoxelShape CEILING_SHAPE = box(2, 11, 0, 14, 16, 16);
    private final Map<List<Object>, VoxelShape> shapes = new HashMap<>();

    public FluorescentStripBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(StripLamp.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(StripPart.PROPERTY, StripPart.SINGLE)
                .setValue(StripLamp.PROPERTY, LampState.EMPTY)
                .setValue(TubeMount.PROPERTY, TubeMount.CEILING));
        for(var state : stateDefinition.getPossibleStates())
            shapes.computeIfAbsent(wayRound(state), key -> TubeMount.rotate(state, CEILING_SHAPE));
    }

    private static List<Object> wayRound(BlockState state) {
        return List.of(state.getValue(HORIZONTAL_AXIS), TubeMount.of(state));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(StripPart.PROPERTY, StripLamp.PROPERTY, TubeMount.PROPERTY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(wayRound(state));
    }

    public BlockState withPart(BlockState state, BlockGetter level, BlockPos pos) {
        return StripRuns.withPart(this, state, level, pos);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var level = ctx.getLevel();
        var pos = ctx.getClickedPos();
        var face = ctx.getClickedFace();
        var against = level.getBlockState(pos.relative(face.getOpposite()));

        var wall = TubeMount.forWall(defaultBlockState(), ctx);
        if(wall != null)
            return withPart(wall, level, pos);

        Direction.Axis axis;
        if(face.getAxis().isHorizontal() && against.is(this) && against.getValue(HORIZONTAL_AXIS) == face.getAxis()) {
            axis = face.getAxis();
        } else {
            axis = ctx.getHorizontalDirection().getAxis();
            boolean sneaking = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
            if(sneaking)
                axis = StripRuns.other(axis);
            else
                axis = StripRuns.align(this, level, pos, axis);
        }
        return withPart(defaultBlockState().setValue(HORIZONTAL_AXIS, axis), level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if(direction.getAxis() == TubeMount.runAxis(state))
            return withPart(state, level, pos);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState updateAfterWrenched(BlockState newState, UseOnContext context) {
        return withPart(newState, context.getLevel(), context.getClickedPos());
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
        var turned = turn.apply(Direction.get(Direction.AxisDirection.NEGATIVE, TubeMount.runAxis(state)));
        var mount = TubeMount.of(state);
        var result = mount.onWall() ? TubeMount.onWall(state, turn.apply(TubeMount.back(state)), mount.upright())
                : state.setValue(HORIZONTAL_AXIS, turned.getAxis());
        if(turned.getAxisDirection() == Direction.AxisDirection.NEGATIVE)
            return result;
        var part = state.getValue(StripPart.PROPERTY);
        return result.setValue(StripPart.PROPERTY, StripPart.of(part.hasPositiveNeighbour(), part.hasNegativeNeighbour()));
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        return TubeMount.of(state).onWall() ? TubeMount.turned(state) : super.getRotatedBlockState(state, targetedFace);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if(hand != InteractionHand.MAIN_HAND)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var be = getBlockEntity(level, pos);
        if(be == null)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return be.useTube(player, hand, stack);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(!player.getItemInHand(hand).isEmpty())
            return InteractionResult.PASS;
        var be = getBlockEntity(level, pos);
        if(be == null)
            return InteractionResult.PASS;
        return be.removeTube(player, hand) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public boolean isProjecting(BlockState state) {
        return !TubeMount.of(state).onWall() && state.getValue(StripLamp.PROPERTY).isLit();
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public Class<FluorescentStripBlockEntity> getBlockEntityClass() {
        return FluorescentStripBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FluorescentStripBlockEntity> getBlockEntityType() {
        return StripRegistry.STRIP_LIGHT_BE.get();
    }
}
