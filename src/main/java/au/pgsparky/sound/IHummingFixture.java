package au.pgsparky.sound;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public interface IHummingFixture {
    boolean isHumming();

    float humPitch();

    SoundEvent humSound();

    default float humGain() {
        return 1f;
    }

    default boolean dynamicPitch() {
        return false;
    }

    @Nullable
    default Vec3 humCentre() {
        return null;
    }
}
