package au.pgsparky.client;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.sound.IHummingFixture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

public class HumSoundInstance extends AbstractTickableSoundInstance {
    private static final float FADE_PER_TICK = 0.004f;

    private static final float BASE_VOLUME = 0.045f;

    private final BlockEntity be;
    private final IHummingFixture fixture;
    private boolean fadingOut;

    public <B extends BlockEntity & IHummingFixture> HumSoundInstance(B be) {
        super(be.humSound(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.be = be;
        this.fixture = be;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.001f;
        this.pitch = be.humPitch();
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.relative = false;
        var centre = be.humCentre();
        if (centre != null) {
            this.x = centre.x;
            this.y = centre.y;
            this.z = centre.z;
        } else {
            var c = be.getBlockPos().getCenter();
            this.x = c.x;
            this.y = c.y + 0.3;
            this.z = c.z;
        }
    }

    public void fadeOut() {
        fadingOut = true;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        float target = (float) (SparkyConfig.get(SparkyConfig.CLIENT.humVolume) * BASE_VOLUME * fixture.humGain());
        if (fadingOut || be.isRemoved() || !fixture.isHumming() || target <= 0) {
            volume -= FADE_PER_TICK * 4;
            if (volume <= 0) {
                volume = 0;
                stop();
            }
            return;
        }
        if (fixture.dynamicPitch()) {
            pitch = Math.max(0.5f, Math.min(2f, fixture.humPitch()));
            volume = target;
            return;
        }
        if (volume < target)
            volume = Math.min(target, volume + FADE_PER_TICK);
        else if (volume > target)
            volume = Math.max(target, volume - FADE_PER_TICK);
    }
}
