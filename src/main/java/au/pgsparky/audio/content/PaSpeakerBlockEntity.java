package au.pgsparky.audio.content;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class PaSpeakerBlockEntity extends SpeakerBlockEntity {
    public static final float OHMS = 8f;

    public PaSpeakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected float ohms() {
        return OHMS;
    }

    @Override
    protected float nominalVolts() {
        return AudioLines.RAIL_VOLTS;
    }

    @Override
    public SpeakerAcoustics acoustics() {
        return SpeakerAcoustics.PA;
    }

    @Override
    public Vec3 soundDirection() {
        BlockState state = getBlockState();
        return state.hasProperty(RackUnitBlock.FACING) ? Vec3.atLowerCornerOf(state.getValue(RackUnitBlock.FACING).getNormal()) : null;
    }

    @Override
    public Vec3 soundPosition() {
        return getBlockPos().getCenter();
    }
}
