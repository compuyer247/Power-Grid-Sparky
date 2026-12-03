package au.pgsparky.switchboard;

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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class SwitchboardBlock extends HorizontalElectricBlock implements IBE<SwitchboardBlockEntity>, ForgivingTerminals {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public static final int TERMINAL_COUNT = 8;

    public static final String[] TERMINAL_GROUPS = {"supply", "lights_50", "lights_100", "emergency"};

    private static final double[] COLUMN_X = {13.4, 9.8, 6.2, 2.6};

    public static final double LIGHTS_KNOB_X = 8.0, LIGHTS_KNOB_Y = 3.475;
    public static final double EMERGENCY_KNOB_X = 8.0, EMERGENCY_KNOB_Y = 10.875;

    public static final double DOOR_FRONT_Z = 5.5;

    private static final double[] LIGHTS_ZONE = {5.25, 17.6, 10.75, 22.6};
    private static final double[] EMERGENCY_ZONE = {6.0, 9.5, 10.0, 13.5};

    private static final TerminalBoundingBox[] NO_TERMINALS = new TerminalBoundingBox[TERMINAL_COUNT];
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[TERMINAL_COUNT];

    static {
        for (int g = 0; g < TERMINAL_GROUPS.length; g++) {
            double x = COLUMN_X[g];
            String group = TERMINAL_GROUPS[g];
            TERMINALS[2 * g] = new TerminalBoundingBox(
                    Component.translatable("pgsparky.switchboard.terminal." + group + "_active").withStyle(ChatFormatting.RED),
                    x - 1.1, 14.3, 7.4, x + 1.1, 16, 9.8).withColor(IDecoratedTerminal.RED);
            TERMINALS[2 * g + 1] = new TerminalBoundingBox(
                    Component.translatable("pgsparky.switchboard.terminal." + group + "_neutral").withStyle(ChatFormatting.BLUE),
                    x - 1.1, 14.3, 11.4, x + 1.1, 16, 13.8).withColor(IDecoratedTerminal.BLUE);
        }
    }

    private static final VoxelShaper LOWER_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(0.5, 0, 5.5, 15.5, 16, 16),
            box(EMERGENCY_KNOB_X - 0.8, EMERGENCY_KNOB_Y - 0.8, 3.8, EMERGENCY_KNOB_X + 0.8, EMERGENCY_KNOB_Y + 0.8, 5.5)),
            Direction.NORTH);
    private static final VoxelShaper UPPER_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            box(0.5, 0, 5.5, 15.5, 14.3, 16),
            box(LIGHTS_KNOB_X - 1.0, LIGHTS_KNOB_Y - 1.0, 3.4, LIGHTS_KNOB_X + 1.0, LIGHTS_KNOB_Y + 1.0, 5.5)), Direction.NORTH);

    public SwitchboardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> state.getValue(HALF) == DoubleBlockHalf.LOWER ? NO_TERMINALS
                        : BlockStateTerminalCollection.each(TERMINALS, t -> rotated(t, state.getValue(HORIZONTAL_FACING))))
                .withShapeMapper(state -> (state.getValue(HALF) == DoubleBlockHalf.UPPER ? UPPER_SHAPE : LOWER_SHAPE)
                        .get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    private static TerminalBoundingBox rotated(TerminalBoundingBox terminal, Direction facing) {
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
        builder.add(HALF);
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
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? IBE.super.newBlockEntity(pos, state) : null;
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
    private static double[] cabinetPoint(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
        double x, z;
        switch (state.getValue(HORIZONTAL_FACING)) {
            case EAST -> { x = local.z; z = 1 - local.x; }
            case SOUTH -> { x = 1 - local.x; z = 1 - local.z; }
            case WEST -> { x = 1 - local.z; z = local.x; }
            default -> { x = local.x; z = local.z; }
        }
        if (z * 16 > DOOR_FRONT_Z + 0.75)
            return null;
        return new double[]{16 - x * 16, local.y * 16 + (state.getValue(HALF) == DoubleBlockHalf.UPPER ? 16 : 0)};
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return InteractionResult.PASS;
        double[] p = cabinetPoint(state, pos, hit.getLocation());
        if (p == null)
            return InteractionResult.PASS;
        SwitchboardControl target = inside(p, LIGHTS_ZONE) ? SwitchboardControl.LIGHTS
                : inside(p, EMERGENCY_ZONE) ? SwitchboardControl.EMERGENCY : null;
        if (target == null)
            return InteractionResult.PASS;
        if (!level.isClientSide)
            withBlockEntityDo(level, mainPos(state, pos), be -> be.turn(target, player.isShiftKeyDown(), player));
        return InteractionResult.SUCCESS;
    }

    private static boolean inside(double[] p, double[] zone) {
        return p[0] >= zone[0] && p[0] <= zone[2] && p[1] >= zone[1] && p[1] <= zone[3];
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<SwitchboardBlockEntity> getBlockEntityClass() {
        return SwitchboardBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SwitchboardBlockEntity> getBlockEntityType() {
        return SwitchboardRegistry.SWITCHBOARD_BE.get();
    }
}
