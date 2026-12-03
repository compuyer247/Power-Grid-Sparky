package au.pgsparky.tube;

import au.pgsparky.sound.IHummingFixture;
import au.pgsparky.strip.StripRegistry;
import net.minecraft.sounds.SoundEvent;

public interface ITubeFixture extends IHummingFixture {
    int tubeCapacity();

    void refreshLampState();

    void tubesChanged();

    @Override
    default SoundEvent humSound() {
        return StripRegistry.TUBE_HUM.get();
    }
}
