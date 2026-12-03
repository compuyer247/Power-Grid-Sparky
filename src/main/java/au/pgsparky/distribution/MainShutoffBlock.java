package au.pgsparky.distribution;

import com.simibubi.create.AllSoundEvents;
import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class MainShutoffBlock extends HorizontalElectricBlock implements IBE<MainShutoffBlockEntity>, ForgivingTerminals {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<MainBreaker> BREAKER = EnumProperty.create("breaker", MainBreaker.class);
    public static final IntegerProperty SETTING = IntegerProperty.create("setting", 0, 2);

    public static final int TERMINAL_COUNT = 4;

    public static final double COVER_Z = 6.0;

    public static final double BREAKER_X0 = 4.5, BREAKER_X1 = 11.5, BREAKER_Y0 = 0.8, BREAKER_Y1 = 9.2, BREAKER_FRONT_Z = 4.0;
    public static final double HANDLE_Y = 5.0;

    public static final double DIAL_X = 8.0, DIAL_Y = 9.5, DIAL_R = 1.6;

    public static final double TOP_Y = 13.5, BOTTOM_Y = 2.5;

    public static final double METER_X0 = 3.0, METER_X1 = 13.0, METER_Y0 = 9.6, METER_Y1 = 13.35, METER_FRONT_Z = 5.2;
    public static final double METER_LCD_X0 = 6.875, METER_LCD_X1 = 12.5, METER_LCD_Y0 = 10.1, METER_LCD_Y1 = 12.85;

    private static final TerminalBoundingBox[] UPPER_TERMINALS = new TerminalBoundingBox[TERMINAL_COUNT];
    private static final TerminalBoundingBox[] LOWER_TERMINALS = new TerminalBoundingBox[TERMINAL_COUNT];

    static {
        UPPER_TERMINALS[0] = new TerminalBoundingBox(Component.translatable("pgsparky.main_shutoff.terminal.line_in")
                .withStyle(ChatFormatting.RED), 6.6, TOP_Y, 7.2, 9.4, TOP_Y + 2.1, 10.0).withColor(IDecoratedTerminal.RED);
        UPPER_TERMINALS[1] = new TerminalBoundingBox(Component.translatable("pgsparky.main_shutoff.terminal.neutral_in")
                .withStyle(ChatFormatting.BLUE), 6.6, TOP_Y, 11.4, 9.4, TOP_Y + 2.1, 14.2).withColor(IDecoratedTerminal.BLUE);
        LOWER_TERMINALS[2] = new TerminalBoundingBox(Component.translatable("pgsparky.main_shutoff.terminal.active_out")
                .withStyle(ChatFormatting.RED), 6.6, BOTTOM_Y - 2.1, 7.2, 9.4, BOTTOM_Y, 10.0).withColor(IDecoratedTerminal.RED);
        LOWER_TERMINALS[3] = new TerminalBoundingBox(Component.translatable("pgsparky.main_shutoff.terminal.neutral_out")
                .withStyle(ChatFormatting.BLUE), 6.6, BOTTOM_Y - 2.1, 11.4, 9.4, BOTTOM_Y, 14.2).withColor(IDecoratedTerminal.BLUE);
    }

    private static final VoxelShaper UPPER_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(1, 0, COVER_Z, 15, TOP_Y, 16),
            box(BREAKER_X0, BREAKER_Y0, BREAKER_FRONT_Z, BREAKER_X1, BREAKER_Y1, COVER_Z),
            box(6.5, 2.0, 1.8, 9.5, 8.0, BREAKER_FRONT_Z),
            box(METER_X0, METER_Y0, METER_FRONT_Z - 0.25, METER_X1, METER_Y1, COVER_Z)), Direction.NORTH);
    private static final VoxelShaper LOWER_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(1, BOTTOM_Y, COVER_Z, 15, 16, 16),
            box(DIAL_X - DIAL_R, DIAL_Y - DIAL_R, COVER_Z - 0.6, DIAL_X + DIAL_R, DIAL_Y + DIAL_R, COVER_Z)), Direction.NORTH);

    public MainShutoffBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(BREAKER, MainBreaker.OFF)
                .setValue(SETTING, 0));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(
                        state.getValue(HALF) == DoubleBlockHalf.UPPER ? UPPER_TERMINALS : LOWER_TERMINALS,
                        t -> rotated(t, state.getValue(HORIZONTAL_FACING))))
                .withShapeMapper(state -> (state.getValue(HALF) == DoubleBlockHalf.UPPER ? UPPER_SHAPE : LOWER_SHAPE)
                        .get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    private static TerminalBoundingBox rotated(TerminalBoundingBox terminal, Direction facing) {
        if (terminal == null)
            return null;
        return switch (facing) {
            case SOUTH -> terminal.rotateAroundY(180);
            case EAST -> terminal.rotateAroundY(90);
            case WEST -> terminal.rotateAroundY(270);
            default -> terminal;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF, BREAKER, SETTING);
    }

    public static BlockPos mainPos(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos : pos.above();
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (pos.getY() + 1 >= level.getMaxBuildHeight() || !level.getBlockState(pos.above()).canBeReplaced(ctx))
            return null;

        return defaultBlockState()
                .setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(HALF, DoubleBlockHalf.LOWER);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        BlockPos main = pos.above();
        super.setPlacedBy(level, main, level.getBlockState(main), placer, stack);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) {
            boolean partner = neighborState.is(this) && neighborState.getValue(HALF) != half
                    && neighborState.getValue(HORIZONTAL_FACING) == state.getValue(HORIZONTAL_FACING);
            if (!partner)
                return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lower = pos.below();
            BlockState lowerState = level.getBlockState(lower);
            if (lowerState.is(this)) {
                level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, lower, Block.getId(lowerState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? IBE.super.newBlockEntity(pos, state)
                : DistributionRegistry.MAIN_SHUTOFF_PROXY_BE.get().create(pos, state);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (context.getPlayer() != null && context.getLevel().isClientSide)
            context.getPlayer().displayClientMessage(
                    Component.translatable("pgsparky.switchboard.message.cant_rotate").withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level instanceof ServerLevel) {
            Player player = context.getPlayer();
            if (player != null && !player.isCreative())
                player.getInventory().placeItemBackInInventory(new ItemStack(this));
            BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? context.getClickedPos() : context.getClickedPos().below();
            if (level.getBlockState(lower).is(this))
                level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            if (level.getBlockState(context.getClickedPos()).is(this))
                level.setBlock(context.getClickedPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            level.playSound(null, context.getClickedPos(), AllSoundEvents.WRENCH_REMOVE.getMainEvent(), SoundSource.BLOCKS,
                    1f, level.random.nextFloat() * 0.5f + 0.5f);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    private static double[] frontPoint(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
        double x, z;
        switch (state.getValue(HORIZONTAL_FACING)) {
            case EAST -> { x = local.z; z = 1 - local.x; }
            case SOUTH -> { x = 1 - local.x; z = 1 - local.z; }
            case WEST -> { x = 1 - local.z; z = local.x; }
            default -> { x = local.x; z = local.z; }
        }
        if (z * 16 > COVER_Z + 0.75)
            return null;
        return new double[]{x * 16, local.y * 16};
    }

    private static boolean onBreaker(BlockState state, @Nullable double[] p) {
        return p != null && state.getValue(HALF) == DoubleBlockHalf.UPPER
                && p[0] >= BREAKER_X0 - 0.3 && p[0] <= BREAKER_X1 + 0.3 && p[1] >= BREAKER_Y0 - 0.3 && p[1] <= BREAKER_Y1 + 0.3;
    }

    private static boolean onMeter(BlockState state, @Nullable double[] p) {
        return p != null && state.getValue(HALF) == DoubleBlockHalf.UPPER
                && p[0] >= METER_X0 - 0.2 && p[0] <= METER_X1 + 0.2 && p[1] >= METER_Y0 - 0.2 && p[1] <= METER_Y1 + 0.2;
    }

    private static boolean onSelector(BlockState state, @Nullable double[] p) {
        if (p == null || state.getValue(HALF) != DoubleBlockHalf.LOWER)
            return false;
        double dx = p[0] - DIAL_X, dy = p[1] - DIAL_Y;
        return dx * dx + dy * dy <= (DIAL_R + 1.2) * (DIAL_R + 1.2);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !stack.is(Tags.Items.TOOLS_WRENCH) || player.isShiftKeyDown())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        double[] p = frontPoint(state, pos, hit.getLocation());
        if (!onSelector(state, p))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide)
            withBlockEntityDo(level, mainPos(state, pos), be -> be.turnSelector(player));
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return InteractionResult.PASS;
        double[] p = frontPoint(state, pos, hit.getLocation());
        if (onMeter(state, p)) {
            if (player.isShiftKeyDown()) {
                if (!player.getMainHandItem().isEmpty())
                    return InteractionResult.PASS;
                if (!level.isClientSide)
                    withBlockEntityDo(level, pos, be -> be.resetMeter(player));
            } else if (level.isClientSide) {
                withBlockEntityDo(level, pos, MainShutoffBlockEntity::nextMeterScreen);
            }
            return InteractionResult.SUCCESS;
        }
        if (onBreaker(state, p)) {
            if (!level.isClientSide)
                withBlockEntityDo(level, mainPos(state, pos), be -> be.flick(player));
            return InteractionResult.SUCCESS;
        }
        if (onSelector(state, p)) {
            if (!level.isClientSide)
                player.displayClientMessage(Component.translatable("pgsparky.main_shutoff.message.selector_tool")
                        .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<MainShutoffBlockEntity> getBlockEntityClass() {
        return MainShutoffBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MainShutoffBlockEntity> getBlockEntityType() {
        return DistributionRegistry.MAIN_SHUTOFF_BE.get();
    }
}
