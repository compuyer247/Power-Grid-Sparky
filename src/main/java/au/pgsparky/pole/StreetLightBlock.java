package au.pgsparky.pole;

import au.pgsparky.block.ForgivingTerminals;
import au.pgsparky.block.IProjectsLight;
import au.pgsparky.led.LedLight;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class StreetLightBlock extends HorizontalElectricBlock implements IBE<StreetLightBlockEntity>, IProjectsLight,
        ForgivingTerminals {
    public static final float RATED_VOLTAGE = 120f;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.street_light.terminal.active").withStyle(ChatFormatting.RED),
                    8.4, 14.8, 12.4, 10.4, 16, 15.2).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.street_light.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.6, 14.8, 12.4, 7.6, 16, 15.2).withColor(IDecoratedTerminal.BLUE),
    };

    private final StreetLightKind kind;

    public StreetLightBlock(StreetLightKind kind, Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(LedLight.PROPERTY, LedLight.OFF));
        VoxelShape north = Shapes.or(
                kind == StreetLightKind.LED ? box(4.5, 10.6, 0.4, 11.5, 13.6, 12) : box(4.4, 9.0, 0.4, 11.6, 14.0, 12),
                box(7, 12, 11, 9, 14, 16),
                box(5.4, 13.4, 12, 10.6, 14.8, 15.6));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH, north));
    }

    public StreetLightKind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LedLight.PROPERTY);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();

        Direction facing = face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, facing);
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos behind = pos.relative(state.getValue(HORIZONTAL_FACING).getOpposite());
        return !level.getBlockState(behind).isAir();
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(HORIZONTAL_FACING).getOpposite() && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean isProjecting(BlockState state) {
        return state.getValue(LedLight.PROPERTY).isLit();
    }

    @Override
    public int projectionRange(int configured) {
        return configured * 2;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<StreetLightBlockEntity> getBlockEntityClass() {
        return StreetLightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StreetLightBlockEntity> getBlockEntityType() {
        return PoleRegistry.STREET_LIGHT_BE.get();
    }
}
