package au.pgsparky.pole;

import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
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

public class PoleTransformerBlock extends HorizontalElectricBlock implements IBE<PoleTransformerBlockEntity>, ForgivingTerminals {
    public static final int LINE = 0, LINE_NEUTRAL = 1, ACTIVE_OUT = 2, NEUTRAL_OUT = 3;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.pole_transformer.terminal.line").withStyle(ChatFormatting.RED),
                    8.5, 11.0, 13.9, 10.7, 13.8, 16.0).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.pole_transformer.terminal.line_neutral").withStyle(ChatFormatting.BLUE),
                    5.3, 11.0, 13.9, 7.5, 13.8, 16.0).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(Component.translatable("pgsparky.pole_transformer.terminal.active_out").withStyle(ChatFormatting.RED),
                    8.3, 5.6, 13.6, 10.5, 7.8, 15.2).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.pole_transformer.terminal.neutral_out").withStyle(ChatFormatting.BLUE),
                    5.5, 5.6, 13.6, 7.7, 7.8, 15.2).withColor(IDecoratedTerminal.BLUE),
    };

    public PoleTransformerBlock(Properties properties) {
        super(properties);
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH,

                Shapes.or(box(5.4, 3.6, 14.0, 10.6, 11.0, 20.0), box(6.4, 4.6, 20.0, 9.6, 9.8, 20.7))));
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
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!level.isClientSide && player != null)
            withBlockEntityDo(level, context.getClickedPos(), be -> be.cycleTap(player));
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<PoleTransformerBlockEntity> getBlockEntityClass() {
        return PoleTransformerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PoleTransformerBlockEntity> getBlockEntityType() {
        return PoleRegistry.POLE_TRANSFORMER_BE.get();
    }
}
