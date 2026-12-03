package au.pgsparky.audio.client.engine;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import au.pgsparky.audio.audio.StereoRole;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record EmitterSpec(BlockPos pos, PlayerKey key, StereoRole role, SpeakerAcoustics acoustics,
                          Vec3 position, @Nullable Vec3 direction, float gain, float drive, float ampClip,
                          double songSeconds, long atNanos, boolean library) {
    boolean sameWire(EmitterSpec other) {
        return key.equals(other.key) && role == other.role && acoustics.equals(other.acoustics);
    }
}
