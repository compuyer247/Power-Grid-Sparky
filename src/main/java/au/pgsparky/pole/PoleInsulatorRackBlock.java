package au.pgsparky.pole;

import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class PoleInsulatorRackBlock extends HorizontalElectricBlock implements IBE<UtilityPoleBlockEntity>, ForgivingTerminals {
    public static final double[][] SPOOL_Y = {{3.0, 7.6}, {8.4, 13.0}};

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.insulator_rack.terminal.lower").withStyle(ChatFormatting.GOLD),
                    5.6, SPOOL_Y[0][0], 11.4, 10.4, SPOOL_Y[0][1], 16).withColor(IDecoratedTerminal.GRAY),
            new TerminalBoundingBox(Component.translatable("pgsparky.insulator_rack.terminal.upper").withStyle(ChatFormatting.GOLD),
                    5.6, SPOOL_Y[1][0], 11.4, 10.4, SPOOL_Y[1][1], 16).withColor(IDecoratedTerminal.GRAY),
    };

    public PoleInsulatorRackBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH,
                Shapes.or(box(7.2, 1.0, 13.0, 8.8, 15.0, 16), box(6.6, 2.6, 12.4, 9.4, 13.4, 15.2))));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, PoleMount.facing(ctx));
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return PoleMount.canSurvive(level, pos, state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(HORIZONTAL_FACING).getOpposite() && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<UtilityPoleBlockEntity> getBlockEntityClass() {
        return UtilityPoleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends UtilityPoleBlockEntity> getBlockEntityType() {
        return PoleRegistry.UTILITY_POLE_BE.get();
    }
}
