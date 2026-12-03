package au.pgsparky.powerpoint;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class HangingPowerPointDropBlock extends HorizontalElectricBlock implements IBE<HangingPowerPointDropBlockEntity>, IPowerOutlets {
    public static final BooleanProperty END = BooleanProperty.create("end");
    public static final BooleanProperty ON = HangingPowerPointBlock.ON, LIT = HangingPowerPointBlock.LIT;

    private static final VoxelShape CABLE = box(7.5, 0, 7.5, 9.1, 16, 9.1);
    private static final VoxelShape[] SHAPES = new VoxelShape[4], END_SHAPES = new VoxelShape[4];
    private static final TerminalBoundingBox[] NONE = new TerminalBoundingBox[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var turn = HangingPowerPointBlock.turn(facing);
            SHAPES[facing.get2DDataValue()] = turn.apply(CABLE);
            END_SHAPES[facing.get2DDataValue()] = turn.apply(Shapes.or(box(7.5, HangingPowerPointBlock.BOX_TOP, 7.5, 9.1, 16, 9.1),
                    HangingPowerPointBlock.BOX));
        }
    }

    public HangingPowerPointDropBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(END, false)
                .setValue(ON, false).setValue(LIT, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> NONE, END, ON, LIT)
                .withShapeMapper(state -> (state.getValue(END) ? END_SHAPES : SHAPES)[state.getValue(HORIZONTAL_FACING).get2DDataValue()])
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(END, ON, LIT);
    }

    @Nullable
    public static BlockPos topOf(LevelReader level, BlockPos pos) {
        BlockPos at = pos;
        for (int i = 0; i < HangingPowerPointBlock.MAX_LENGTH; i++) {
            at = at.above();
            BlockState state = level.getBlockState(at);
            if (state.is(PowerPointRegistry.HANGING_POWER_POINT.get()))
                return state.getValue(HangingPowerPointBlock.LENGTH) > i ? at : null;
            if (!state.is(PowerPointRegistry.HANGING_POWER_POINT_DROP.get()))
                return null;
        }
        return null;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.UP && !(neighborState.is(this) && !neighborState.getValue(END)
                || neighborState.is(PowerPointRegistry.HANGING_POWER_POINT.get()) && neighborState.getValue(HangingPowerPointBlock.LENGTH) > 0))
            return Blocks.AIR.defaultBlockState();
        if (direction == Direction.DOWN && !state.getValue(END) && !neighborState.is(this))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos top = topOf(level, pos);
        if (!level.isClientSide && top != null)
            level.destroyBlock(top, !player.isCreative(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        BlockPos top = topOf(context.getLevel(), context.getClickedPos());
        if (top == null)
            return InteractionResult.PASS;
        BlockState topState = context.getLevel().getBlockState(top);
        return PowerPointRegistry.HANGING_POWER_POINT.get().onWrenched(topState, new UseOnContext(context.getLevel(), context.getPlayer(),
                context.getHand(), context.getItemInHand(), new BlockHitResult(Vec3.atCenterOf(top), context.getClickedFace(), top, false)));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        BlockPos top = topOf(context.getLevel(), context.getClickedPos());
        if (top == null)
            return InteractionResult.PASS;
        BlockState topState = context.getLevel().getBlockState(top);
        return PowerPointRegistry.HANGING_POWER_POINT.get().onSneakWrenched(topState, new UseOnContext(context.getLevel(), context.getPlayer(),
                context.getHand(), context.getItemInHand(), new BlockHitResult(Vec3.atCenterOf(top), context.getClickedFace(), top, false)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(PowerPointRegistry.HANGING_POWER_POINT_ITEM.get());
    }

    @Override
    public int outletIndexAt(BlockState state, BlockPos pos, Vec3 hit) {
        return state.getValue(END) && HangingPowerPointBlock.OUTLET.check(pos, hit) ? 0 : -1;
    }

    @Override
    public TerminalBoundingBox outletBox(BlockState state, int outlet) {
        return HangingPowerPointBlock.OUTLET;
    }

    @Override
    public Direction plugFacing(BlockState state) {
        return Direction.DOWN;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.CHAIN) && hand == InteractionHand.MAIN_HAND) {
            BlockPos top = topOf(level, pos);
            if (!level.isClientSide && top != null)
                HangingPowerPointBlock.adjust(level, top, player, stack, player.isShiftKeyDown());
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !state.getValue(END))
            return InteractionResult.PASS;
        if (outletIndexAt(state, pos, hit.getLocation()) >= 0) {
            if (!player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            return PowerPointCordHandler.unplug(level, pos, 0, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        BlockPos top = topOf(level, pos);
        if (top == null)
            return InteractionResult.PASS;
        HangingPowerPointBlock.flick(level, top, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return false;
    }

    @Override
    public Class<HangingPowerPointDropBlockEntity> getBlockEntityClass() {
        return HangingPowerPointDropBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HangingPowerPointDropBlockEntity> getBlockEntityType() {
        return PowerPointRegistry.HANGING_POWER_POINT_DROP_BE.get();
    }
}
