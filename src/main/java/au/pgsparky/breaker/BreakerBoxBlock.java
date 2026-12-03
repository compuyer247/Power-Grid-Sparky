package au.pgsparky.breaker;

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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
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

public class BreakerBoxBlock extends HorizontalElectricBlock implements IBE<BreakerBoxBlockEntity>, ForgivingTerminals {
    private static final VoxelShaper SHAPE = shaper(BreakerLayout.SMALL, 0);

    public BreakerBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> BlockStateTerminalCollection.each(terminalsFor(state),
                        t -> rotated(t, state.getValue(HORIZONTAL_FACING))))
                .withShapeMapper(state -> shapeFor(state).get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    public BreakerLayout layout() {
        return BreakerLayout.SMALL;
    }

    public int blockIndex(BlockState state) {
        return 0;
    }

    public BlockPos mainPos(BlockState state, BlockPos pos) {
        return pos;
    }

    protected TerminalBoundingBox[] terminalsFor(BlockState state) {
        return SMALL_TERMINALS;
    }

    protected VoxelShaper shapeFor(BlockState state) {
        return SHAPE;
    }

    private static final TerminalBoundingBox[] SMALL_TERMINALS = terminals(BreakerLayout.SMALL, 0);

    protected static TerminalBoundingBox[] terminals(BreakerLayout layout, int block) {
        TerminalBoundingBox[] t = new TerminalBoundingBox[layout.terminalCount()];
        double supplyU = layout.supplyTerminalU();
        if (BreakerLayout.blockOf(supplyU) == block) {
            t[0] = terminal(Component.translatable("pgsparky.breaker.terminal.supply_active"), supplyU, true);
            t[1] = terminal(Component.translatable("pgsparky.breaker.terminal.supply_neutral"), supplyU, false);
        }
        for (int way = 0; way < layout.ways(); way++) {
            double u = layout.terminalU(way);
            String volts = BreakerSections.NAMES[layout.rowOf(way)];
            if (BreakerLayout.blockOf(u) != block)
                continue;
            t[BreakerLayout.activeTerminal(way)] = terminal(Component.translatable("pgsparky.distribution_board.terminal.way_active", way + 1, volts), u, true);
            t[BreakerLayout.neutralTerminal(way)] = terminal(Component.translatable("pgsparky.distribution_board.terminal.way_neutral", way + 1, volts), u, false);
        }
        return t;
    }

    private static TerminalBoundingBox terminal(Component name, double u, boolean active) {
        double x = BreakerLayout.modelX(u);
        double w = BreakerLayout.TERMINAL_HALF_WIDTH;
        return new TerminalBoundingBox(name.copy().withStyle(active ? ChatFormatting.RED : ChatFormatting.BLUE),
                x - w, BreakerLayout.TERMINAL_Y0, active ? BreakerLayout.ACTIVE_Z0 : BreakerLayout.NEUTRAL_Z0,
                x + w, BreakerLayout.TERMINAL_Y1, active ? BreakerLayout.ACTIVE_Z1 : BreakerLayout.NEUTRAL_Z1)
                .withColor(active ? IDecoratedTerminal.RED : IDecoratedTerminal.BLUE);
    }

    protected static VoxelShaper shaper(BreakerLayout layout, int block) {
        double boxU0 = layout.width() == 16 ? 0.25 : 0.5;
        double boxU1 = layout.width() - boxU0;
        double railU0 = layout.railU(), railU1 = layout.railEndU();
        double lo = block * 16, hi = lo + 16;
        VoxelShape shape = Shapes.or(
                uBox(Math.max(lo, boxU0), Math.min(hi, boxU1), block, BreakerLayout.BOX_Y0, BreakerLayout.BOX_FRONT_Z,
                        BreakerLayout.BOX_Y1, 16),
                uBox(Math.max(lo, railU0), Math.min(hi, railU1), block, BreakerLayout.BODY_Y0, BreakerLayout.BODY_FRONT_Z,
                        BreakerLayout.BODY_Y1, BreakerLayout.BOX_FRONT_Z));
        return VoxelShaper.forHorizontal(shape, Direction.NORTH);
    }

    private static VoxelShape uBox(double u0, double u1, int block, double y0, double z0, double y1, double z1) {
        double offset = (block + 1) * 16;
        return box(offset - u1, y0, z0, offset - u0, y1, z1);
    }

    protected static TerminalBoundingBox rotated(TerminalBoundingBox terminal, Direction facing) {
        if (terminal == null)
            return null;
        return switch (facing) {
            case SOUTH -> terminal.rotateAroundY(180);
            case EAST -> terminal.rotateAroundY(90);
            case WEST -> terminal.rotateAroundY(270);
            default -> terminal;
        };
    }

    protected static Direction placementFacing(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, placementFacing(ctx));
    }

    @Nullable
    protected double[] frontPoint(BlockState state, BlockPos pos, Vec3 hit) {
        Vec3 local = hit.subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction facing = state.getValue(HORIZONTAL_FACING);
        double x, z;
        switch (facing) {
            case EAST -> { x = local.z; z = 1 - local.x; }
            case SOUTH -> { x = 1 - local.x; z = 1 - local.z; }
            case WEST -> { x = 1 - local.z; z = local.x; }
            default -> { x = local.x; z = local.z; }
        }
        x *= 16;
        z *= 16;
        if (z > BreakerLayout.BOX_FRONT_Z + 0.5)
            return null;
        double u = (blockIndex(state) + 1) * 16 - x;
        return new double[]{u, local.y * 16, z};
    }

    protected boolean onTestButton(BlockState state, BlockPos pos, Vec3 hit, int way) {
        double[] p = frontPoint(state, pos, hit);
        return p != null && Math.abs(p[0] - layout().slotCentreU(way)) <= BreakerLayout.TEST_HALF_WIDTH * layout().scale() + 0.25
                && p[1] >= BreakerLayout.TEST_Y0 - 0.15 && p[1] <= BreakerLayout.TEST_Y1 + 0.2;
    }

    private static final int MAIN = -2, NOTHING = -1;

    private int railAt(BlockState state, BlockPos pos, Vec3 hit) {
        double[] p = frontPoint(state, pos, hit);
        if (p == null || p[1] < BreakerLayout.BODY_Y0 - 0.6 || p[1] > BreakerLayout.BODY_Y1 + 0.6)
            return NOTHING;
        return layout().onMain(p[0]) ? MAIN : layout().slotAt(p[0]);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        int way = Math.max(NOTHING, railAt(state, pos, hit.getLocation()));

        boolean rcd = stack.getItem() instanceof RcdItem;
        if (stack.getItem() instanceof CircuitBreakerItem || rcd) {
            if (level.isClientSide)
                return ItemInteractionResult.SUCCESS;
            withBlockEntityDo(level, mainPos(state, pos), be -> {
                int target = way;
                if (target < 0) {
                    if (rcd && !be.isOccupied(be.rcdHole()))
                        target = be.rcdHole();
                    for (int w = 0; w < be.ways() && target < 0; w++)
                        if (!be.isOccupied(w) && !(rcd && be.rowOf(w) == BreakerSections.V240))
                            target = w;
                    if (target < 0) {
                        player.displayClientMessage(Component.translatable("pgsparky.breaker.message.full")
                                .withStyle(ChatFormatting.GOLD), true);
                        return;
                    }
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
        int way = railAt(state, pos, hit.getLocation());
        if (way == NOTHING)
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            boolean sneaking = player.isShiftKeyDown();
            boolean testButton = way >= 0 && onTestButton(state, pos, hit.getLocation(), way);
            withBlockEntityDo(level, mainPos(state, pos), be -> {
                if (way == MAIN)
                    be.toggleMain(player);
                else if (!be.isOccupied(way))
                    player.displayClientMessage(be.emptyMessage(way), true);
                else if (sneaking)
                    be.takeOut(way, player);
                else if (be.hasRcd(way) && testButton)
                    be.testRcd(way, player);
                else
                    be.flick(way, player);
            });
        }
        return InteractionResult.SUCCESS;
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
                for (ItemStack breaker : be.takeAllBreakers())
                    if (player != null)
                        player.getInventory().placeItemBackInInventory(breaker);
                    else
                        Block.popResource(level, main, breaker);
            });
            if (player != null && !player.isCreative())
                player.getInventory().placeItemBackInInventory(new ItemStack(this));
            removeWithoutDrops(level, state, context.getClickedPos());
            level.playSound(null, context.getClickedPos(), AllSoundEvents.WRENCH_REMOVE.getMainEvent(), SoundSource.BLOCKS,
                    1f, level.random.nextFloat() * 0.5f + 0.5f);
        }
        return InteractionResult.SUCCESS;
    }

    protected void removeWithoutDrops(Level level, BlockState state, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BreakerBoxBlockEntity be)
            for (ItemStack breaker : be.takeAllBreakers())
                Block.popResource(level, pos, breaker);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<BreakerBoxBlockEntity> getBlockEntityClass() {
        return BreakerBoxBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BreakerBoxBlockEntity> getBlockEntityType() {
        return BreakerRegistry.BREAKER_BOX_BE.get();
    }

    public static Direction rightOf(Direction facing) {
        return SwitchboardSide.rightOf(facing);
    }
}
