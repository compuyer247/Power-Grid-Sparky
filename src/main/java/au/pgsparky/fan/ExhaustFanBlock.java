package au.pgsparky.fan;

import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ExhaustFanBlock extends ElectricBlock implements IBE<ExhaustFanBlockEntity>, IAcceptCord, CeilingBlock,
        SpecialBlockItemRequirement {
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 3);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    public static final BooleanProperty MASTER = BooleanProperty.create("master");
    public static final BooleanProperty IN_TILE = BooleanProperty.create("in_tile");

    public static final float[] RATED_POWER = {0, 30f, 120f, 300f};
    public static final float RATED_VOLTAGE = 240f;

    private static final double MARGIN = 1.0;
    public static final double SURFACE_BOTTOM = 10.5, TILE_HOUSING_TOP = 8.5;

    public static final double SURFACE_ROTOR_Y = 12.2, TILE_ROTOR_Y = 2.2;

    public static final double SURFACE_BRACKET_Y = 14.9, TILE_BRACKET_Y = 7.4;

    private static final TerminalBoundingBox[] TILE_TERMINALS = {
            new TerminalBoundingBox(Component.translatable("pgsparky.exhaust_fan.terminal.active").withStyle(ChatFormatting.RED),
                    9.0, 9.8, 7.3, 10.4, 11.0, 8.7).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.exhaust_fan.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.6, 9.8, 7.3, 7.0, 11.0, 8.7).withColor(IDecoratedTerminal.BLUE),
    };
    private static final TerminalBoundingBox[] NO_TERMINALS = new TerminalBoundingBox[2];
    private static final VoxelShape TERMINAL_BOX = box(5, TILE_HOUSING_TOP, 6.2, 11, 9.8, 9.8);

    public ExhaustFanBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(SIZE, 1).setValue(PART, 0).setValue(MASTER, true)
                .setValue(IN_TILE, false).setValue(CeilingTiles.LIGHT_TILE, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> state.getValue(MASTER) && state.getValue(IN_TILE) ? TILE_TERMINALS : NO_TERMINALS)
                .withShapeMapper(ExhaustFanBlock::partShape)
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SIZE, PART, MASTER, IN_TILE, CeilingTiles.LIGHT_TILE);
    }

    public static int size(BlockState state) {
        return state.getValue(SIZE);
    }

    public static int column(BlockState state) {
        return state.getValue(PART) % state.getValue(SIZE);
    }

    public static int row(BlockState state) {
        return state.getValue(PART) / state.getValue(SIZE);
    }

    public static BlockPos origin(BlockState state, BlockPos pos) {
        return pos.offset(-column(state), 0, -row(state));
    }

    public static List<BlockPos> footprint(BlockPos origin, int size) {
        List<BlockPos> list = new ArrayList<>(size * size);
        for (int z = 0; z < size; z++)
            for (int x = 0; x < size; x++)
                list.add(origin.offset(x, 0, z));
        return list;
    }

    @Nullable
    public BlockPos masterPos(BlockGetter level, BlockState state, BlockPos pos) {
        if (state.getValue(MASTER))
            return pos;
        for (BlockPos p : footprint(origin(state, pos), size(state))) {
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(MASTER) && s.getValue(SIZE) == size(state))
                return p;
        }
        return null;
    }

    public static BlockState leftBehind(BlockState state) {
        return state.getValue(IN_TILE) ? CeilingTiles.emptyTile(state) : Blocks.AIR.defaultBlockState();
    }

    private static VoxelShape partShape(BlockState state) {
        int size = size(state), col = column(state), row = row(state);
        double inset = state.getValue(IN_TILE) ? MARGIN + 0.5 : MARGIN - 0.5;
        double x0 = col == 0 ? inset : 0, x1 = col == size - 1 ? 16 - inset : 16;
        double z0 = row == 0 ? inset : 0, z1 = row == size - 1 ? 16 - inset : 16;
        if (!state.getValue(IN_TILE))
            return box(x0, SURFACE_BOTTOM, z0, x1, 16, z1);
        VoxelShape shape = Shapes.or(box(0, 0, 0, 16, 2, 16), box(x0, 2, z0, x1, TILE_HOUSING_TOP, z1));
        return state.getValue(MASTER) ? Shapes.or(shape, TERMINAL_BOX) : shape;
    }

    private static boolean ceilingAbove(LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        return level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ceilingAbove(ctx.getLevel(), ctx.getClickedPos()))
            return null;
        return defaultBlockState();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(IN_TILE) || ceilingAbove(level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP && !state.getValue(IN_TILE) && !canSurvive(state, level, pos))
            return leftBehind(state);
        if (direction.getAxis().isHorizontal()) {
            int size = size(state);
            int col = column(state) + direction.getStepX(), row = row(state) + direction.getStepZ();
            if (col >= 0 && col < size && row >= 0 && row < size) {
                boolean partOfUs = neighborState.is(this) && neighborState.getValue(SIZE) == size
                        && neighborState.getValue(IN_TILE) == state.getValue(IN_TILE)
                        && neighborState.getValue(PART) == col + row * size;
                if (!partOfUs)
                    return leftBehind(state);
            }
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && !state.getValue(MASTER)) {
            BlockPos master = masterPos(level, state, pos);
            if (master != null) {
                BlockState masterState = level.getBlockState(master);
                if (level.getBlockEntity(master) instanceof ExhaustFanBlockEntity be)
                    be.dropNothing();
                level.setBlock(master, leftBehind(masterState), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && state.getValue(MASTER) && !state.is(newState.getBlock()) && !newState.isAir()
                && level.getBlockEntity(pos) instanceof ExhaustFanBlockEntity be && be.dropsItself())
            Block.popResource(level, pos, new ItemStack(FanRegistry.EXHAUST_FAN_ITEM.get()));
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(MASTER) ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel))
            return InteractionResult.SUCCESS;
        BlockPos master = masterPos(level, state, context.getClickedPos());
        if (master == null)
            return InteractionResult.PASS;
        BlockState masterState = level.getBlockState(master);
        Player player = context.getPlayer();
        int size = size(masterState);
        for (int step = 1; step < 3; step++) {
            int next = (size - 1 + step) % 3 + 1;
            BlockPos origin = findOrigin(level, masterState, master, next);
            if (origin == null) {
                if (player != null)
                    player.displayClientMessage(Component.translatable("pgsparky.exhaust_fan.message.no_room", next, next)
                            .withStyle(ChatFormatting.GOLD), true);
                continue;
            }
            resize(level, masterState, master, origin, next);
            if (player != null)
                player.displayClientMessage(Component.translatable("pgsparky.exhaust_fan.message.size", next, next,
                        String.format("%.0f", RATED_POWER[next])), true);
            level.playSound(null, master, AllSoundEvents.WRENCH_ROTATE.getMainEvent(), SoundSource.BLOCKS, 1f, 1.1f - 0.1f * next);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    private BlockPos findOrigin(Level level, BlockState masterState, BlockPos master, int size) {
        Set<BlockPos> ours = new HashSet<>(footprint(origin(masterState, master), size(masterState)));
        boolean inTile = masterState.getValue(IN_TILE);
        List<int[]> offsets = new ArrayList<>();
        for (int z = 0; z < size; z++)
            for (int x = 0; x < size; x++)
                offsets.add(new int[]{x, z});
        double mid = (size - 1) / 2.0;
        offsets.sort(Comparator.comparingDouble(o -> Math.abs(o[0] - mid) + Math.abs(o[1] - mid)));
        for (int[] o : offsets) {
            BlockPos origin = master.offset(-o[0], 0, -o[1]);
            boolean fits = true;
            for (BlockPos p : footprint(origin, size)) {
                if (ours.contains(p))
                    continue;
                BlockState there = level.getBlockState(p);
                fits = inTile ? CeilingTiles.isTile(there) : there.canBeReplaced() && ceilingAbove(level, p);
                if (!fits)
                    break;
            }
            if (fits)
                return origin;
        }
        return null;
    }

    private void resize(Level level, BlockState masterState, BlockPos master, BlockPos origin, int size) {
        List<BlockPos> old = footprint(origin(masterState, master), size(masterState));
        List<BlockPos> fresh = footprint(origin, size);
        boolean inTile = masterState.getValue(IN_TILE);

        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (BlockPos p : old) {
            BlockState s = level.getBlockState(p);
            if (!fresh.contains(p) && !p.equals(master) && s.is(this))
                level.setBlock(p, leftBehind(s), quiet);
        }
        for (int i = 0; i < fresh.size(); i++) {
            BlockPos p = fresh.get(i);
            BlockState before = level.getBlockState(p);
            boolean lightTile = inTile && (before.is(this) ? before.getValue(CeilingTiles.LIGHT_TILE) : CeilingTiles.isLight(before));
            level.setBlock(p, defaultBlockState().setValue(SIZE, size).setValue(PART, i).setValue(MASTER, p.equals(master))
                    .setValue(IN_TILE, inTile).setValue(CeilingTiles.LIGHT_TILE, lightTile), quiet);
        }
        Set<BlockPos> changed = new HashSet<>(old);
        changed.addAll(fresh);
        for (BlockPos p : changed)
            level.updateNeighborsAt(p, level.getBlockState(p).getBlock());
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level instanceof ServerLevel) {
            BlockPos master = masterPos(level, state, context.getClickedPos());
            Player player = context.getPlayer();
            if (player != null && !player.isCreative())
                player.getInventory().placeItemBackInInventory(new ItemStack(FanRegistry.EXHAUST_FAN_ITEM.get()));
            if (master != null) {
                if (level.getBlockEntity(master) instanceof ExhaustFanBlockEntity be)
                    be.dropNothing();

                level.setBlock(master, leftBehind(level.getBlockState(master)), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            } else {
                level.setBlock(context.getClickedPos(), leftBehind(state), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
            level.playSound(null, context.getClickedPos(), AllSoundEvents.WRENCH_REMOVE.getMainEvent(), SoundSource.BLOCKS,
                    1f, level.random.nextFloat() * 0.5f + 0.5f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(IN_TILE) && placementHelper(state, level, pos, player, hand, hit) == InteractionResult.SUCCESS)
            return ItemInteractionResult.SUCCESS;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public @Nullable AutoCordEndpoint getEndpoint(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        BlockPos master = state.is(this) ? masterPos(level, state, context.getClickedPos()) : null;
        if (master == null)
            return null;
        var facing = context.getClickedFace();
        var loc = context.getClickLocation().relative(facing, 3 / 16f);
        return new AutoCordEndpoint(master, 0, 1, loc, facing);
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(FanRegistry.EXHAUST_FAN_ITEM.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        List<ItemStack> items = new ArrayList<>();
        if (state.getValue(IN_TILE))
            items.add(CeilingTiles.tileStack(state));
        if (state.getValue(MASTER))
            items.add(new ItemStack(FanRegistry.EXHAUST_FAN_ITEM.get()));
        return items.isEmpty() ? ItemRequirement.NONE : new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, items);
    }

    @Override
    public Class<ExhaustFanBlockEntity> getBlockEntityClass() {
        return ExhaustFanBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ExhaustFanBlockEntity> getBlockEntityType() {
        return FanRegistry.EXHAUST_FAN_BE.get();
    }
}
