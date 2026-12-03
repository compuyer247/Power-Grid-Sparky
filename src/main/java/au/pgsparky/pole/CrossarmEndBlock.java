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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class CrossarmEndBlock extends HorizontalElectricBlock implements IBE<UtilityPoleBlockEntity>, ForgivingTerminals {
    public static final EnumProperty<PoleWood> WOOD = EnumProperty.create("wood", PoleWood.class);

    public static final double INSULATOR_X = 8, INSULATOR_Z = 7.5;

    public static final double ARM_TIP_Z = 2.5;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.utility_pole.terminal.insulator").withStyle(ChatFormatting.GOLD),
                    INSULATOR_X - 2.2, UtilityPoleBlock.ARM_Y1, INSULATOR_Z - 2.2,
                    INSULATOR_X + 2.2, 16, INSULATOR_Z + 2.2).withColor(IDecoratedTerminal.GRAY),
    };

    public CrossarmEndBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WOOD, PoleWood.OAK));
        setTerminalCollection(horizontalNorthTerminals(this, TERMINALS_NORTH,
                box(UtilityPoleBlock.ARM_Z0, UtilityPoleBlock.ARM_Y0, ARM_TIP_Z,
                        UtilityPoleBlock.ARM_Z1, UtilityPoleBlock.ARM_Y1, 16)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WOOD);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return null;
    }

    public static BlockPos polePos(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(HORIZONTAL_FACING).getOpposite());
    }

    private static boolean poleHoldsIt(BlockState state, BlockState pole) {
        return UtilityPoleBlock.hasArmAlong(pole, state.getValue(HORIZONTAL_FACING).getAxis());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return poleHoldsIt(state, level.getBlockState(polePos(state, pos)));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(HORIZONTAL_FACING).getOpposite() && !poleHoldsIt(state, neighborState))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock())) {
            BlockPos pole = polePos(state, pos);
            if (poleHoldsIt(state, level.getBlockState(pole)))
                UtilityPoleBlock.removeCrossarm(level, pole, null);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative())
            UtilityPoleBlock.removeCrossarm(level, polePos(state, pos), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide)
            UtilityPoleBlock.removeCrossarm(level, polePos(state, context.getClickedPos()), context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return onWrenched(state, context);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(PoleRegistry.CROSSARM.get());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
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
