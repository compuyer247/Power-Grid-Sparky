package au.pgsparky.audio.content;

import com.simibubi.create.foundation.block.IBE;
import au.pgsparky.audio.audio.SpeakerAcoustics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

import java.util.EnumMap;
import java.util.Map;

public class WallSpeakerBlock extends RackUnitBlock implements IBE<WallSpeakerBlockEntity> {
    public enum Kind {
        LINE_100V(500f, AudioLines.LINE_VOLTS, SpeakerAcoustics.WALL_100V),

        EIGHT_OHM(8f, AudioLines.RAIL_VOLTS, SpeakerAcoustics.WALL_8OHM);

        final float ohms;
        final float nominalVolts;
        final SpeakerAcoustics acoustics;

        Kind(float ohms, float nominalVolts, SpeakerAcoustics acoustics) {
            this.ohms = ohms;
            this.nominalVolts = nominalVolts;
            this.acoustics = acoustics;
        }
    }

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.NORTH, Block.box(3, 2, 9, 13, 14, 16));
        SHAPES.put(Direction.EAST, Block.box(0, 2, 3, 7, 14, 13));
        SHAPES.put(Direction.SOUTH, Block.box(3, 2, 0, 13, 14, 7));
        SHAPES.put(Direction.WEST, Block.box(9, 2, 3, 16, 14, 13));
    }

    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4, 14, 11, 7, 16, 14).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 9, 14, 11, 12, 16, 14).withColor(IDecoratedTerminal.GRAY)
    };

    private final Kind kind;

    public WallSpeakerBlock(Properties properties, Kind kind) {
        super(properties, SHAPES::get, TERMINALS);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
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
    public Class<WallSpeakerBlockEntity> getBlockEntityClass() {
        return WallSpeakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WallSpeakerBlockEntity> getBlockEntityType() {
        return ModContent.WALL_SPEAKER_BE.get();
    }
}
