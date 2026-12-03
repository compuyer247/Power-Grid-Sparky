package au.pgsparky.audio.content;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CeilingSpeakerBlockEntity extends SpeakerBlockEntity {
    private static final float TAP_OHMS = 100f * 100f / 3f;

    public CeilingSpeakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected float ohms() {
        return TAP_OHMS;
    }

    @Override
    protected float nominalVolts() {
        return AudioLines.LINE_VOLTS;
    }

    @Override
    public SpeakerAcoustics acoustics() {
        return SpeakerAcoustics.CEILING_100V;
    }

    @Override
    public Vec3 soundDirection() {
        return new Vec3(0, -1, 0);
    }

    @Override
    public Vec3 soundPosition() {
        return getBlockPos().getBottomCenter();
    }
}
