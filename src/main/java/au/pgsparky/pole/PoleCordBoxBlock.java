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
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;

public class PoleCordBoxBlock extends HorizontalElectricBlock implements IBE<UtilityPoleBlockEntity>, IAcceptCord,
        ForgivingTerminals {
    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.cord_box.terminal.active").withStyle(ChatFormatting.RED),
                    8.2, 12.4, 12.4, 10.4, 14.2, 14.8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.cord_box.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.6, 12.4, 12.4, 7.8, 14.2, 14.8).withColor(IDecoratedTerminal.BLUE),
    };

    public PoleCordBoxBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH,
                Shapes.or(box(4.6, 3.6, 11.6, 11.4, 12.4, 16), box(7.0, 2.8, 12.8, 9.0, 3.6, 14.8))));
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
    public boolean renderPlug() {
        return true;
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
