package au.pgsparky.meter;

import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class SmartMeterBlock extends HorizontalElectricBlock implements IBE<SmartMeterBlockEntity> {
    public static final int ACTIVE_IN = 0, NEUTRAL_IN = 1, ACTIVE_OUT = 2, NEUTRAL_OUT = 3;

    public static final double FRONT_Z = 11.5;
    public static final double LCD_X0 = 4.5, LCD_X1 = 11.5, LCD_Y0 = 10.6, LCD_Y1 = 13.0;
    public static final double LED_X = 11.0, LED_Y = 9.7;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            terminal("active_in", 11.2, true),
            terminal("neutral_in", 8.9, false),
            terminal("active_out", 5.7, true),
            terminal("neutral_out", 3.4, false),
    };

    private static TerminalBoundingBox terminal(String name, double x0, boolean active) {
        return new TerminalBoundingBox(Component.translatable("pgsparky.smart_meter.terminal." + name)
                .withStyle(active ? ChatFormatting.RED : ChatFormatting.BLUE),
                x0, 1.5, 11.7, x0 + 1.4, 3.0, 12.5).withColor(active ? IDecoratedTerminal.RED : IDecoratedTerminal.BLUE);
    }

    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(3, 3.5, 11.5, 13, 14.5, 16),
            box(3, 1, 12.5, 13, 3.5, 16),
            box(3.4, 1.5, 11.7, 12.6, 3.0, 12.5)), Direction.NORTH);

    public SmartMeterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(TERMINALS_NORTH,
                        t -> switch (state.getValue(HORIZONTAL_FACING)) {
                            case SOUTH -> t.rotateAroundY(180);
                            case EAST -> t.rotateAroundY(90);
                            case WEST -> t.rotateAroundY(270);
                            default -> t;
                        }))
                .withShapeMapper(state -> SHAPE.get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return defaultBlockState().setValue(HORIZONTAL_FACING,
                face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            if (!level.isClientSide)
                withBlockEntityDo(level, pos, be -> be.reset(player));
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide)
            withBlockEntityDo(level, pos, SmartMeterBlockEntity::nextScreen);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<SmartMeterBlockEntity> getBlockEntityClass() {
        return SmartMeterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SmartMeterBlockEntity> getBlockEntityType() {
        return MeterRegistry.SMART_METER_BE.get();
    }
}
