package au.pgsparky.led;

import au.pgsparky.block.IProjectsLight;
import au.pgsparky.strip.fixture.StripRuns;
import au.pgsparky.strip.fixture.strip.StripPart;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;

public class LedPanelBlock extends HorizontalAxisElectricBlock implements IAcceptConnector, IBE<LedSurfacePanelBlockEntity>, IProjectsLight {
    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontalAxis(box(4, 14.5, 0, 12, 16, 16), Direction.Axis.Z);

    public LedPanelBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(StripPart.PROPERTY, StripPart.SINGLE)
                .setValue(LedLight.PROPERTY, LedLight.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(StripPart.PROPERTY, LedLight.PROPERTY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(state.getValue(HORIZONTAL_AXIS));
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

        Direction.Axis axis;
        if(face.getAxis().isHorizontal() && against.is(this) && against.getValue(HORIZONTAL_AXIS) == face.getAxis()) {
            axis = face.getAxis();
        } else {
            axis = ctx.getHorizontalDirection().getAxis();
            boolean sneaking = ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown();
            axis = sneaking ? StripRuns.other(axis) : StripRuns.align(this, level, pos, axis);
        }
        return withPart(defaultBlockState().setValue(HORIZONTAL_AXIS, axis), level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if(direction.getAxis() == state.getValue(HORIZONTAL_AXIS))
            return withPart(state, level, pos);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState updateAfterWrenched(BlockState newState, UseOnContext context) {
        return withPart(newState, context.getLevel(), context.getClickedPos());
    }

    @Override
    public boolean isProjecting(BlockState state) {
        return state.getValue(LedLight.PROPERTY).isLit();
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public Class<LedSurfacePanelBlockEntity> getBlockEntityClass() {
        return LedSurfacePanelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedSurfacePanelBlockEntity> getBlockEntityType() {
        return LedRegistry.LED_PANEL_BE.get();
    }
}
