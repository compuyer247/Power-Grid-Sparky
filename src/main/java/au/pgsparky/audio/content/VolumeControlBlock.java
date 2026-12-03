package au.pgsparky.audio.content;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

import java.util.EnumMap;
import java.util.Map;

public class VolumeControlBlock extends RackUnitBlock implements IBE<VolumeControlBlockEntity> {
    public static final int MAX_LEVEL = 10;
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, MAX_LEVEL);

    public static final double DB_PER_STEP = 2.0;

    public static final int IN_POSITIVE = 0, IN_COMMON = 1, OUT_POSITIVE = 2, OUT_COMMON = 3;

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, Block.box(3, 1, 13, 13, 15.5, 16));
        SHAPES.put(Direction.EAST, Block.box(0, 1, 3, 3, 15.5, 13));
        SHAPES.put(Direction.SOUTH, Block.box(3, 1, 0, 13, 15.5, 3));
        SHAPES.put(Direction.WEST, Block.box(13, 1, 3, 16, 15.5, 13));
    }

    static final double[][] TERMINAL_X = {{10.75, 13}, {8.25, 10.5}, {5.5, 7.75}, {3, 5.25}};

    private static TerminalBoundingBox terminal(String name, int index, int color) {
        double[] x = TERMINAL_X[index];
        return new TerminalBoundingBox(Component.translatable("gridaudio.volume_control.terminal." + name),
                x[0], 13, 13.5, x[1], 15.5, 16).withColor(color);
    }

    private static final TerminalBoundingBox[] TERMINALS = {
            terminal("in_positive", IN_POSITIVE, IDecoratedTerminal.RED),
            terminal("in_common", IN_COMMON, IDecoratedTerminal.GRAY),
            terminal("out_positive", OUT_POSITIVE, IDecoratedTerminal.RED),
            terminal("out_common", OUT_COMMON, IDecoratedTerminal.GRAY)
    };

    public VolumeControlBlock(Properties properties) {
        super(properties, SHAPES::get, TERMINALS);
        registerDefaultState(defaultBlockState().setValue(LEVEL, MAX_LEVEL));
    }

    public static double gain(int level) {
        if (level <= 0)
            return 0;
        return Math.pow(10, -(MAX_LEVEL - Math.min(level, MAX_LEVEL)) * DB_PER_STEP / 20);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LEVEL);
    }

    @Override
    protected boolean isSignalTerminal(int terminal) {
        return false;
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return stack.is(ModContent.SPEAKER_WIRE.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int step = player.isShiftKeyDown() ? -1 : 1;
        int next = Math.clamp(state.getValue(LEVEL) + step, 0, MAX_LEVEL);
        if (!level.isClientSide) {
            if (next != state.getValue(LEVEL))
                setLevel(level, pos, state, next);
            player.displayClientMessage(next == 0 ? Component.translatable("gridaudio.volume_control.off")
                    : Component.translatable("gridaudio.volume_control.level", next,
                    String.format(java.util.Locale.ROOT, "%.0f", -(MAX_LEVEL - next) * DB_PER_STEP)), true);
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.15f, step < 0 ? 0.8f : 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void setLevel(Level level, BlockPos pos, BlockState state, int value) {
        level.setBlock(pos, state.setValue(LEVEL, Math.clamp(value, 0, MAX_LEVEL)), 3);
        if (level.getBlockEntity(pos) instanceof VolumeControlBlockEntity control)
            control.rebuildIfNeeded();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos behind = pos.relative(facing.getOpposite());
        return level.getBlockState(behind).isFaceSturdy(level, behind, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public Class<VolumeControlBlockEntity> getBlockEntityClass() {
        return VolumeControlBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends VolumeControlBlockEntity> getBlockEntityType() {
        return ModContent.VOLUME_CONTROL_BE.get();
    }
}
