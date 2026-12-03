package au.pgsparky.audio.content;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class WallSpeakerBlockEntity extends SpeakerBlockEntity {
    public WallSpeakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private WallSpeakerBlock.Kind kind() {
        return getBlockState().getBlock() instanceof WallSpeakerBlock block ? block.kind() : WallSpeakerBlock.Kind.LINE_100V;
    }

    @Override
    protected float ohms() {
        return kind().ohms;
    }

    @Override
    protected float nominalVolts() {
        return kind().nominalVolts;
    }

    @Override
    public SpeakerAcoustics acoustics() {
        return kind().acoustics;
    }

    @Override
    public Vec3 soundDirection() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(RackUnitBlock.FACING) ? state.getValue(RackUnitBlock.FACING) : Direction.NORTH;
        return Vec3.atLowerCornerOf(facing.getNormal());
    }

    @Override
    public Vec3 soundPosition() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(RackUnitBlock.FACING) ? state.getValue(RackUnitBlock.FACING) : Direction.NORTH;
        return getBlockPos().getCenter().relative(facing, 0.3);
    }
}
