package au.pgsparky.audio.content;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import au.pgsparky.audio.audio.StereoRole;
import au.pgsparky.audio.eas.EasAlert;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SubwooferBlockEntity extends SpeakerBlockEntity {
    public SubwooferBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void receiveProgram(AudioProgram program, long until, float gain, StereoRole role) {
        if (EasAlert.fromSound(program.sound()) != null)
            clearProgram();
        else
            super.receiveProgram(program, until, gain, StereoRole.MONO);
    }

    @Override
    public boolean isSubwoofer() {
        return true;
    }

    @Override
    protected float ohms() {
        return 8f;
    }

    @Override
    protected float nominalVolts() {
        return AudioLines.RAIL_VOLTS;
    }

    @Override
    public SpeakerAcoustics acoustics() {
        return SpeakerAcoustics.SUBWOOFER;
    }

    @Override
    public Vec3 soundPosition() {
        return getBlockPos().getCenter();
    }
}
