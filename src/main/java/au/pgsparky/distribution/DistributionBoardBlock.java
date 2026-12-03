package au.pgsparky.distribution;

import au.pgsparky.breaker.BreakerLayout;
import au.pgsparky.breaker.CircuitBreakerItem;
import au.pgsparky.breaker.RcdItem;
import au.pgsparky.switchboard.SwitchboardSide;
import com.simibubi.create.AllSoundEvents;
import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

import static au.pgsparky.distribution.DistributionBoardBlockEntity.RCD_HOLE;
import static au.pgsparky.distribution.DistributionBoardBlockEntity.WAYS;

public class DistributionBoardBlock extends HorizontalElectricBlock implements IBE<DistributionBoardBlockEntity>, ForgivingTerminals {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<SwitchboardSide> SIDE = EnumProperty.create("side", SwitchboardSide.class);

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public static final int TERMINAL_COUNT = 2 + 2 * WAYS;

    public static final double PITCH = BreakerLayout.PITCH;

    private static final double[] SLOT_U = {4.75, 11.75, 4.75, 11.75, 23.75, 28.1, 20.25, 27.25, 19.4};

    public static final double[] ROW_Y0 = {16.8, 1.8};

    private static final int[] WAY_ROW = {0, 0, 1, 1, 0, 0, 1, 1, 0};

    public static final double[][] SECTION_LABEL = {{8.25, 27.75}, {23.75, 27.75}, {23.75, 12.75}};
    public static final double TERMINAL_Y0 = 0.4, TERMINAL_Y1 = 2.9, BREAKER_Y0 = 3.4;

    public static final double TERMINAL_WIDTH = 2.8, TERMINAL_GAP = 0.15;

    public static final double COVER_Z = 10.0, BREAKER_FRONT_Z = BreakerLayout.BODY_FRONT_Z, TERMINAL_FRONT_Z = 8.8;

    public static final double DOOR_FRONT_Z = 6.2, DOOR_BACK_Z = 7.0, HINGE_Z = 6.6, HINGE_U = 0.5;

    public static final double SUPPLY_U = 2.0;

    public static final double[] TOP_TERMINAL_U = {4.9, 7.8, 10.7, 13.6, 19.0, 22.5, 26.0, 29.5};

    public static double wayY0(int way) {
        return ROW_Y0[WAY_ROW[way]];
    }

    public static double breakerDy(int way) {
        return wayY0(way) + BREAKER_Y0 - BreakerLayout.BODY_Y0;
    }

    public static double toggleY(int way) {
        return BreakerLayout.TOGGLE_Y + breakerDy(way);
    }

    public static double wayCentreU(int way) {
        return SLOT_U[way];
    }

    public static double breakerU(int way) {
        return wayCentreU(way) - PITCH / 2;
    }

    private static final TerminalBoundingBox[][] TERMINALS = new TerminalBoundingBox[4][];

    static {
        for (int part = 0; part < 4; part++)
            TERMINALS[part] = new TerminalBoundingBox[TERMINAL_COUNT];

        double sx = 16 - SUPPLY_U, w = BreakerLayout.TERMINAL_HALF_WIDTH;
        TERMINALS[2][0] = new TerminalBoundingBox(Component.translatable("pgsparky.distribution_board.terminal.supply_active")
                .withStyle(ChatFormatting.RED), sx - w, BreakerLayout.TERMINAL_Y0, BreakerLayout.ACTIVE_Z0,
                sx + w, BreakerLayout.TERMINAL_Y1, BreakerLayout.ACTIVE_Z1).withColor(IDecoratedTerminal.RED);
        TERMINALS[2][1] = new TerminalBoundingBox(Component.translatable("pgsparky.distribution_board.terminal.supply_neutral")
                .withStyle(ChatFormatting.BLUE), sx - w, BreakerLayout.TERMINAL_Y0, BreakerLayout.NEUTRAL_Z0,
                sx + w, BreakerLayout.TERMINAL_Y1, BreakerLayout.NEUTRAL_Z1).withColor(IDecoratedTerminal.BLUE);

        for (int way = 0; way < WAYS; way++) {
            int row = DistributionBoardBlockEntity.rowOfWay(way);
            double u = TOP_TERMINAL_U[way];
            boolean right = u >= 16;
            double x = (right ? 32 : 16) - u;
            int part = 2 + (right ? 1 : 0);
            String volts = DistributionBoardBlockEntity.ROW_NAMES[row];
            TERMINALS[part][2 + 2 * way] = new TerminalBoundingBox(
                    Component.translatable("pgsparky.distribution_board.terminal.way_active", way + 1, volts).withStyle(ChatFormatting.RED),
                    x - w, BreakerLayout.TERMINAL_Y0, BreakerLayout.ACTIVE_Z0, x + w, BreakerLayout.TERMINAL_Y1, BreakerLayout.ACTIVE_Z1)
                    .withColor(IDecoratedTerminal.RED);
            TERMINALS[part][3 + 2 * way] = new TerminalBoundingBox(
                    Component.translatable("pgsparky.distribution_board.terminal.way_neutral", way + 1, volts).withStyle(ChatFormatting.BLUE),
                    x - w, BreakerLayout.TERMINAL_Y0, BreakerLayout.NEUTRAL_Z0, x + w, BreakerLayout.TERMINAL_Y1, BreakerLayout.NEUTRAL_Z1)
                    .withColor(IDecoratedTerminal.BLUE);
        }
    }

    private static final VoxelShaper[] CLOSED = new VoxelShaper[4], OPENED = new VoxelShaper[4];

    static {
        for (int part = 0; part < 4; part++) {
            boolean upper = part >= 2, right = part % 2 == 1;
            double x0 = right ? 0.5 : 0, x1 = right ? 16 : 15.5, y0 = upper ? 0 : 0.5, y1 = upper ? 14 : 16;
            CLOSED[part] = VoxelShaper.forHorizontal(box(x0, y0, DOOR_FRONT_Z, x1, y1, 16), Direction.NORTH);

            VoxelShape side = right ? box(0.5, y0, DOOR_BACK_Z, 1.3, y1, BREAKER_FRONT_Z)
                    : box(14.7, y0, DOOR_BACK_Z, 15.5, y1, BREAKER_FRONT_Z);
            VoxelShape edge = upper ? box(x0, 13.2, DOOR_BACK_Z, x1, 14, BREAKER_FRONT_Z)
                    : box(x0, 0.5, DOOR_BACK_Z, x1, 1.3, BREAKER_FRONT_Z);
            VoxelShape door = right ? box(0, y0, 0, 0.9, y1, DOOR_BACK_Z) : box(15.1, y0, 0, 16, y1, DOOR_BACK_Z);
            OPENED[part] = VoxelShaper.forHorizontal(Shapes.or(box(x0, y0, BREAKER_FRONT_Z, x1, y1, 16), side, edge, door),
                    Direction.NORTH);
        }
    }

    public DistributionBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(SIDE, SwitchboardSide.LEFT)
                .setValue(OPEN, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(TERMINALS[part(state)],
                        t -> rotated(t, state.getValue(HORIZONTAL_FACING))))
                .withShapeMapper(state -> shaper(state).get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    private static int part(BlockState state) {
        return (state.getValue(HALF) == DoubleBlockHalf.UPPER ? 2 : 0) + (state.getValue(SIDE) == SwitchboardSide.RIGHT ? 1 : 0);
    }

    private static VoxelShaper shaper(BlockState state) {
        return (state.getValue(OPEN) ? OPENED : CLOSED)[part(state)];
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
        builder.add(HALF, SIDE, OPEN);
    }

    public static Direction rightOf(Direction facing) {
        return SwitchboardSide.rightOf(facing);
    }

    public static BlockPos mainPos(BlockState state, BlockPos pos) {
        BlockPos p = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos : pos.above();
        if (state.getValue(SIDE) == SwitchboardSide.RIGHT)
            p = p.relative(rightOf(state.getValue(HORIZONTAL_FACING)).getOpposite());
        return p;
    }

    public static BlockPos lowerLeftPos(BlockState state, BlockPos pos) {
        return mainPos(state, pos).below();
    }

    public static Vec3 boardPoint(BlockPos main, Direction facing, double u, double y, double z) {
        double x = (16 - u) / 16, zz = z / 16;
        double wx, wz;
        switch (facing) {
            case EAST -> { wx = 1 - zz; wz = x; }
            case SOUTH -> { wx = 1 - x; wz = 1 - zz; }
            case WEST -> { wx = zz; wz = 1 - x; }
            default -> { wx = x; wz = zz; }
        }
        BlockPos lowerLeft = main.below();
        return new Vec3(lowerLeft.getX() + wx, lowerLeft.getY() + y / 16, lowerLeft.getZ() + wz);
    }

    private boolean isPart(BlockState state, Direction facing, DoubleBlockHalf half, SwitchboardSide side) {
        return state.is(this) && state.getValue(HORIZONTAL_FACING) == facing
                && state.getValue(HALF) == half && state.getValue(SIDE) == side;
    }

    private static boolean free(BlockPlaceContext ctx, BlockPos pos) {
        Level level = ctx.getLevel();
        return pos.getY() < level.getMaxBuildHeight() && level.getBlockState(pos).canBeReplaced(ctx);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();

        Direction facing = ctx.getHorizontalDirection().getOpposite();
        Direction right = rightOf(facing);

        for (SwitchboardSide side : SwitchboardSide.values()) {
            BlockPos other = pos.relative(side == SwitchboardSide.LEFT ? right : right.getOpposite());
            if (free(ctx, pos.above()) && free(ctx, other) && free(ctx, other.above()))
                return defaultBlockState().setValue(HORIZONTAL_FACING, facing).setValue(HALF, DoubleBlockHalf.LOWER).setValue(SIDE, side);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        SwitchboardSide side = state.getValue(SIDE);
        BlockPos other = pos.relative(side.towardsOther(facing));
        BlockState otherState = state.setValue(SIDE, side.opposite());
        level.setBlock(other, otherState, Block.UPDATE_ALL);
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        level.setBlock(other.above(), otherState.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        BlockPos main = mainPos(state, pos);
        super.setPlacedBy(level, main, level.getBlockState(main), placer, stack);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        DoubleBlockHalf half = state.getValue(HALF);
        SwitchboardSide side = state.getValue(SIDE);
        if (direction == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) {
            DoubleBlockHalf otherHalf = half == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER;
            if (!isPart(neighborState, facing, otherHalf, side))
                return Blocks.AIR.defaultBlockState();
        } else if (direction == side.towardsOther(facing)) {
            if (!isPart(neighborState, facing, half, side.opposite()))
                return Blocks.AIR.defaultBlockState();
        }

        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos lowerLeft = lowerLeftPos(state, pos);
            BlockState lowerLeftState = level.getBlockState(lowerLeft);
            if (!lowerLeft.equals(pos) && lowerLeftState.is(this)) {
                level.setBlock(lowerLeft, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, lowerLeft, Block.getId(lowerLeftState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return part(state) == 2 ? IBE.super.newBlockEntity(pos, state)
                : DistributionRegistry.DISTRIBUTION_BOARD_PROXY_BE.get().create(pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DistributionBoardBlockEntity be)
            for (ItemStack item : be.takeAllBreakers())
                Block.popResource(level, pos, item);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? mirrored : mirrored.setValue(SIDE, state.getValue(SIDE).opposite());
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level instanceof ServerLevel) {
            Player player = context.getPlayer();
            BlockPos main = mainPos(state, context.getClickedPos());
            withBlockEntityDo(level, main, be -> {
                for (ItemStack item : be.takeAllBreakers())
                    if (player != null)
                        player.getInventory().placeItemBackInInventory(item);
                    else
                        Block.popResource(level, main, item);
            });
            if (player != null && !player.isCreative())
                player.getInventory().placeItemBackInInventory(new ItemStack(this));
            BlockPos lowerLeft = lowerLeftPos(state, context.getClickedPos());
            if (level.getBlockState(lowerLeft).is(this))
                level.setBlock(lowerLeft, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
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
        if (z * 16 > COVER_Z + 0.75)
            return null;
        double u = (state.getValue(SIDE) == SwitchboardSide.LEFT ? 16 : 32) - x * 16;
        double y = local.y * 16 + (state.getValue(HALF) == DoubleBlockHalf.UPPER ? 16 : 0);
        return new double[]{u, y};
    }

    private static int wayAt(@Nullable double[] p) {
        if (p == null)
            return -1;
        for (int way = 0; way <= RCD_HOLE; way++) {
            double y0 = wayY0(way) + BREAKER_Y0;
            if (Math.abs(p[0] - wayCentreU(way)) <= PITCH / 2 + 0.4
                    && p[1] >= y0 - 0.6 && p[1] <= y0 + (BreakerLayout.BODY_Y1 - BreakerLayout.BODY_Y0) + 0.6)
                return way;
        }
        return -1;
    }

    private static int sectionAt(@Nullable double[] p) {
        if (p == null)
            return -1;
        if (p[0] < 16)
            return DistributionBoardBlockEntity.SECTION_120;
        return p[1] >= 15.4 ? DistributionBoardBlockEntity.SECTION_240 : DistributionBoardBlockEntity.SECTION_12;
    }

    private static boolean onTestButton(double[] p, int way) {
        double dy = breakerDy(way);
        return Math.abs(p[0] - wayCentreU(way)) <= BreakerLayout.TEST_HALF_WIDTH + 0.25
                && p[1] >= BreakerLayout.TEST_Y0 + dy - 0.15 && p[1] <= BreakerLayout.TEST_Y1 + dy + 0.2;
    }

    private void setDoors(Level level, BlockState state, BlockPos pos, boolean open) {
        BlockPos main = mainPos(state, pos);
        BlockPos right = main.relative(rightOf(state.getValue(HORIZONTAL_FACING)));
        for (BlockPos part : new BlockPos[]{main, main.below(), right, right.below()}) {
            BlockState there = level.getBlockState(part);
            if (there.is(this))
                level.setBlock(part, there.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        Vec3 at = boardPoint(main, state.getValue(HORIZONTAL_FACING), 16, 16, DOOR_FRONT_Z);
        level.playSound(null, at.x, at.y, at.z, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS,
                0.55f, 0.95f + level.random.nextFloat() * 0.1f);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        double[] p = cabinetPoint(state, pos, hit.getLocation());
        int way = wayAt(p);
        boolean rcd = stack.getItem() instanceof RcdItem;
        if (!state.getValue(OPEN) && (rcd || stack.getItem() instanceof CircuitBreakerItem || stack.is(Tags.Items.TOOLS_WRENCH))) {
            if (!level.isClientSide)
                setDoors(level, state, pos, true);
            return ItemInteractionResult.SUCCESS;
        }
        if ((stack.getItem() instanceof CircuitBreakerItem || rcd) && p != null) {
            if (!level.isClientSide)
                withBlockEntityDo(level, mainPos(state, pos), be -> {
                    int target = way;

                    int row = sectionAt(p);
                    if (target < 0 && rcd && row == DistributionBoardBlockEntity.SECTION_240)
                        target = RCD_HOLE;
                    for (int w = 0; w < WAYS && target < 0; w++)
                        if ((row < 0 || DistributionBoardBlockEntity.rowOfWay(w) == row) && !be.isOccupied(w))
                            target = w;
                    if (target < 0) {
                        player.displayClientMessage(Component.translatable("pgsparky.breaker.message.full")
                                .withStyle(ChatFormatting.GOLD), true);
                        return;
                    }
                    if (rcd)
                        be.installRcd(target, stack, player);
                    else
                        be.install(target, stack, player);
                });
            return ItemInteractionResult.SUCCESS;
        }
        if (stack.is(Tags.Items.TOOLS_WRENCH) && way >= 0) {
            if (!level.isClientSide)
                withBlockEntityDo(level, mainPos(state, pos), be -> {
                    if (be.isOccupied(way))
                        be.cycleRating(way, false, player);
                });
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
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
        boolean open = state.getValue(OPEN);
        int way = open ? wayAt(p) : -1;
        if (way < 0) {
            if (!level.isClientSide)
                setDoors(level, state, pos, !open);
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide) {
            boolean sneaking = player.isShiftKeyDown();
            boolean test = onTestButton(p, way);
            withBlockEntityDo(level, mainPos(state, pos), be -> {
                if (!be.isOccupied(way))
                    player.displayClientMessage(be.emptyMessage(way), true);
                else if (sneaking)
                    be.takeOut(way, player);
                else if (be.hasRcd(way) && test)
                    be.testRcd(way, player);
                else
                    be.flick(way, player);
            });
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<DistributionBoardBlockEntity> getBlockEntityClass() {
        return DistributionBoardBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DistributionBoardBlockEntity> getBlockEntityType() {
        return DistributionRegistry.DISTRIBUTION_BOARD_BE.get();
    }
}
