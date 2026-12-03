package au.pgsparky.powerpoint;

import au.pgsparky.block.ModelTurn;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.lightswitch.LightSwitchRegistry;
import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.info.Current;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Voltage;

import java.util.List;

public class HangingPowerPointBlock extends HorizontalElectricBlock implements IBE<HangingPowerPointBlockEntity>,
        IHaveElectricProperties, IPowerOutlets {
    public static final BooleanProperty ON = BooleanProperty.create("on");

    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public static final int MAX_LENGTH = 8;
    public static final IntegerProperty LENGTH = IntegerProperty.create("length", 0, MAX_LENGTH);

    public static final BooleanProperty TILE = BooleanProperty.create("tile");

    public static final int SUPPLY_ACTIVE = 2, SUPPLY_NEUTRAL = 3;

    public static final double BOX_TOP = 10.0, BOX_FRONT_Z = 6.55, SOCKET_Y = 3.3;
    public static final double ROCKER_Y = 7.55;

    private static final TerminalBoundingBox ACTIVE = new TerminalBoundingBox(
            Component.translatable("pgsparky.power_point.terminal.active").withStyle(ChatFormatting.RED),
            8.6, 14.6, 7.3, 9.8, 15.3, 8.7).withColor(IDecoratedTerminal.RED);
    private static final TerminalBoundingBox NEUTRAL = new TerminalBoundingBox(
            Component.translatable("pgsparky.power_point.terminal.neutral").withStyle(ChatFormatting.BLUE),
            6.2, 14.6, 7.3, 7.4, 15.3, 8.7).withColor(IDecoratedTerminal.BLUE);

    private static final TerminalBoundingBox TILE_ACTIVE = new TerminalBoundingBox(ACTIVE.getName(), 8.6, 3.6, 7.3, 9.8, 4.5, 8.7)
            .withColor(IDecoratedTerminal.RED);
    private static final TerminalBoundingBox TILE_NEUTRAL = new TerminalBoundingBox(NEUTRAL.getName(), 6.2, 3.6, 7.3, 7.4, 4.5, 8.7)
            .withColor(IDecoratedTerminal.BLUE);

    static final TerminalBoundingBox OUTLET = new TerminalBoundingBox(IDecoratedTerminal.SOCKET, 6.0, SOCKET_Y - 0.6, 6.0, 10.0, SOCKET_Y + 0.6, 10.0);

    static final VoxelShape BOX = Shapes.or(box(6.2, 5.2, 6.5, 9.8, BOX_TOP, 9.4), box(5.2, SOCKET_Y, 5.2, 10.8, 5.5, 10.8));
    private static final VoxelShape CABLE = box(7.5, 0, 7.5, 9.1, 16, 9.1);
    private static final VoxelShape ROSE = box(6, 15.3, 6, 10, 16, 10);
    private static final VoxelShape HANGING = Shapes.or(ROSE, box(7.5, BOX_TOP, 7.5, 9.1, 15.3, 9.1), BOX);
    private static final VoxelShape LET_DOWN = Shapes.or(ROSE, box(7.5, 0, 7.5, 9.1, 15.3, 9.1));
    private static final VoxelShape IN_TILE = Shapes.or(box(0, 0, 0, 16, 2, 16), box(5.5, 2, 5.5, 10.5, 3.6, 10.5));

    private static final TerminalBoundingBox[][][] TERMINALS = new TerminalBoundingBox[3][4][];
    private static final VoxelShape[][] SHAPES = new VoxelShape[3][4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            ModelTurn turn = turn(facing);
            int f = facing.get2DDataValue();
            TERMINALS[0][f] = TERMINALS[1][f] = BlockStateTerminalCollection.each(new TerminalBoundingBox[]{null, null, ACTIVE, NEUTRAL}, turn::apply);
            TERMINALS[2][f] = BlockStateTerminalCollection.each(new TerminalBoundingBox[]{null, null, TILE_ACTIVE, TILE_NEUTRAL}, turn::apply);
            SHAPES[0][f] = turn.apply(HANGING);
            SHAPES[1][f] = turn.apply(LET_DOWN);
            SHAPES[2][f] = turn.apply(IN_TILE);
        }
    }

    static ModelTurn turn(Direction facing) {
        return new ModelTurn(0, ((int) facing.toYRot() + 180) % 360);
    }

    private static int form(BlockState state) {
        return state.getValue(TILE) ? 2 : state.getValue(LENGTH) > 0 ? 1 : 0;
    }

    public HangingPowerPointBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(ON, false).setValue(LIT, false)
                .setValue(LENGTH, 0).setValue(TILE, false).setValue(CeilingTiles.LIGHT_TILE, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> TERMINALS[form(state)][state.getValue(HORIZONTAL_FACING).get2DDataValue()], ON, LIT,
                        CeilingTiles.LIGHT_TILE)
                .withShapeMapper(state -> SHAPES[form(state)][state.getValue(HORIZONTAL_FACING).get2DDataValue()])
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON, LIT, LENGTH, TILE, CeilingTiles.LIGHT_TILE);
    }

    @Override
    public int outletIndexAt(BlockState state, BlockPos pos, Vec3 hit) {
        return state.getValue(LENGTH) == 0 && !state.getValue(TILE) && OUTLET.check(pos, hit) ? 0 : -1;
    }

    @Override
    public TerminalBoundingBox outletBox(BlockState state, int outlet) {
        return OUTLET;
    }

    @Override
    public Direction plugFacing(BlockState state) {
        return Direction.DOWN;
    }

    public static BlockPos socketPos(BlockState state, BlockPos pos) {
        return pos.below(state.getValue(LENGTH));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(TILE) || Block.canSupportCenter(level, pos.above(), Direction.DOWN);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();

        if (direction == Direction.DOWN && state.getValue(LENGTH) > 0 && !neighborState.is(PowerPointRegistry.HANGING_POWER_POINT_DROP.get()))
            level.scheduleTick(pos, this, 1);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LENGTH) > 0 && !level.getBlockState(pos.below()).is(PowerPointRegistry.HANGING_POWER_POINT_DROP.get()))
            level.destroyBlock(pos, true);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos();
            Direction facing = state.getValue(HORIZONTAL_FACING).getClockWise();
            level.setBlock(pos, state.setValue(HORIZONTAL_FACING, facing), Block.UPDATE_ALL);
            forEachDrop(level, pos, state, (at, drop) -> level.setBlock(at, drop.setValue(HORIZONTAL_FACING, facing), Block.UPDATE_ALL));
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (!state.getValue(TILE))
            return super.onSneakWrenched(state, context);
        Player player = context.getPlayer();
        if (player != null && !player.isCreative() && state.getValue(LENGTH) > 0)
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.CHAIN, state.getValue(LENGTH)));
        return CeilingTiles.removeAttachment(context, new ItemStack(PowerPointRegistry.HANGING_POWER_POINT_ITEM.get()), state);
    }

    interface DropVisitor {
        void visit(BlockPos pos, BlockState state);
    }

    static void forEachDrop(LevelAccessor level, BlockPos top, BlockState state, DropVisitor visitor) {
        for (int i = 1; i <= state.getValue(LENGTH); i++) {
            BlockState drop = level.getBlockState(top.below(i));
            if (!drop.is(PowerPointRegistry.HANGING_POWER_POINT_DROP.get()))
                return;
            visitor.visit(top.below(i), drop);
        }
    }

    static void showOnBox(Level level, BlockPos top, BlockState state) {
        if (state.getValue(LENGTH) == 0)
            return;
        BlockPos at = socketPos(state, top);
        BlockState box = level.getBlockState(at);
        if (box.is(PowerPointRegistry.HANGING_POWER_POINT_DROP.get()) && (box.getValue(ON) != state.getValue(ON) || box.getValue(LIT) != state.getValue(LIT)))
            level.setBlock(at, box.setValue(ON, state.getValue(ON)).setValue(LIT, state.getValue(LIT)), Block.UPDATE_CLIENTS);
    }

    public static boolean adjust(Level level, BlockPos top, Player player, ItemStack chain, boolean up) {
        BlockState state = level.getBlockState(top);
        if (!state.is(PowerPointRegistry.HANGING_POWER_POINT.get()))
            return false;
        int length = state.getValue(LENGTH);
        if (PowerPointCordHandler.pluggedIn(level, socketPos(state, top), 0) != null) {
            player.displayClientMessage(Component.translatable("pgsparky.hanging_power_point.message.unplug").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        int next = length + (up ? -1 : 1);
        if (next < (state.getValue(TILE) ? 1 : 0)) {
            player.displayClientMessage(Component.translatable("pgsparky.hanging_power_point.message.shortest").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        if (next > MAX_LENGTH) {
            player.displayClientMessage(Component.translatable("pgsparky.hanging_power_point.message.longest", MAX_LENGTH)
                    .withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        if (!up && !level.getBlockState(top.below(next)).canBeReplaced()) {
            player.displayClientMessage(Component.translatable("pgsparky.hanging_power_point.message.no_room").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        BlockState drop = PowerPointRegistry.HANGING_POWER_POINT_DROP.get().defaultBlockState()
                .setValue(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING)).setValue(ON, state.getValue(ON)).setValue(LIT, state.getValue(LIT));
        int flags = Block.UPDATE_ALL;
        if (up) {
            level.setBlock(top, state.setValue(LENGTH, next), flags);
            if (next > 0)
                level.setBlock(top.below(next), drop.setValue(HangingPowerPointDropBlock.END, true), flags);
            level.setBlock(top.below(length), Blocks.AIR.defaultBlockState(), flags);
            if (!player.isCreative())
                player.getInventory().placeItemBackInInventory(new ItemStack(Items.CHAIN));
        } else {
            level.setBlock(top.below(next), drop.setValue(HangingPowerPointDropBlock.END, true), flags);
            if (length > 0)
                level.setBlock(top.below(length), drop.setValue(HangingPowerPointDropBlock.END, false), flags);
            level.setBlock(top, state.setValue(LENGTH, next), flags);
            if (!player.isCreative())
                chain.shrink(1);
        }
        level.playSound(null, top.below(next), up ? SoundEvents.CHAIN_BREAK : SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7f, 1.1f);
        player.displayClientMessage(Component.translatable("pgsparky.hanging_power_point.message.length", next), true);
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.CHAIN) && hand == InteractionHand.MAIN_HAND) {
            if (!level.isClientSide)
                adjust(level, pos, player, stack, player.isShiftKeyDown());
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
        if (outletIndexAt(state, pos, hit.getLocation()) >= 0) {
            if (!player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            return PowerPointCordHandler.unplug(level, pos, 0, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }

        if (state.getValue(LENGTH) > 0 || state.getValue(TILE))
            return InteractionResult.PASS;
        flick(level, pos, player);
        return InteractionResult.SUCCESS;
    }

    static void flick(Level level, BlockPos top, Player player) {
        if (level.isClientSide)
            return;
        BlockState state = level.getBlockState(top);
        if (!state.is(PowerPointRegistry.HANGING_POWER_POINT.get()))
            return;
        boolean on = !state.getValue(ON);
        BlockState now = state.setValue(ON, on);
        level.setBlock(top, now, Block.UPDATE_ALL);
        showOnBox(level, top, now);
        if (level.getBlockEntity(top) instanceof HangingPowerPointBlockEntity be)
            be.setOn(on);
        float volume = 0.45f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (volume > 0)
            level.playSound(null, socketPos(state, top), on ? LightSwitchRegistry.CLICK_ON.get() : LightSwitchRegistry.CLICK_OFF.get(),
                    SoundSource.BLOCKS, volume, 1.05f + level.random.nextFloat() * 0.1f);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(PowerPointRegistry.HANGING_POWER_POINT_ITEM.get());
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public void appendProperties(ItemStack stack, Player player, List<Component> tooltip) {
        Voltage.max(250, player, tooltip);
        Current.max(10, player, tooltip);
    }

    @Override
    public Class<HangingPowerPointBlockEntity> getBlockEntityClass() {
        return HangingPowerPointBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HangingPowerPointBlockEntity> getBlockEntityType() {
        return PowerPointRegistry.HANGING_POWER_POINT_BE.get();
    }
}
