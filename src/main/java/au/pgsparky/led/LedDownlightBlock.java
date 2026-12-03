package au.pgsparky.led;

import au.pgsparky.block.IProjectsLight;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;

public class LedDownlightBlock extends HorizontalElectricBlock implements IBE<LedFixtureBlockEntity>, IAcceptConnector, IProjectsLight, ILedFixture {
    public static final float RATED_POWER = 10f;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.led_downlight.terminal.active").withStyle(ChatFormatting.RED),
                    9.6, 14.3, 3.0, 11.0, 15.5, 4.0).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.led_downlight.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.0, 14.3, 3.0, 6.4, 15.5, 4.0).withColor(IDecoratedTerminal.BLUE),
    };
    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(4, 13.8, 4, 12, 16, 12),
            box(5, 14.3, 3, 11, 15.5, 4)), Direction.NORTH);

    public LedDownlightBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(LedLight.PROPERTY, LedLight.OFF));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(TERMINALS_NORTH, t -> switch (state.getValue(HORIZONTAL_FACING)) {
                    case SOUTH -> t.rotateAroundY(180);
                    case EAST -> t.rotateAroundY(90);
                    case WEST -> t.rotateAroundY(270);
                    default -> t;
                }), LedLight.PROPERTY)
                .withShapeMapper(state -> SHAPE.get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LedLight.PROPERTY);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public float ratedPower() {
        return RATED_POWER;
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
    public Class<LedFixtureBlockEntity> getBlockEntityClass() {
        return LedFixtureBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedFixtureBlockEntity> getBlockEntityType() {
        return LedRegistry.LED_FIXTURE_BE.get();
    }
}
