package au.pgsparky.audio.rack;

import au.pgsparky.audio.audio.StereoRole;
import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioLines;
import au.pgsparky.audio.content.SpeakerBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import java.util.Set;

public class PowerAmpModule extends AmpModule {
    public static final int CHANNEL_A = 0;
    public static final int CHANNEL_B = 1;
    private static final float OUTPUT_OHMS = 0.05f;

    private static final float TRIP_AMPS = AudioLines.RAIL_VOLTS / 3.2f;

    private boolean mono;
    private boolean busOn;
    private boolean onBattery;

    public PowerAmpModule() {
        super(ModuleType.POWER_AMP, 2);
    }

    private static final java.util.List<Knob> KNOBS = java.util.List.of(new Knob(72, 46, 16), new Knob(168, 46, 16));

    @Override
    protected java.util.List<Knob> levelKnobs() {
        return KNOBS;
    }

    @Override
    protected double ratedVolts() {
        return AudioLines.RAIL_VOLTS;
    }

    @Override
    public float outputOhms() {
        return OUTPUT_OHMS;
    }

    @Override
    public double tripAmps() {
        return TRIP_AMPS;
    }

    @Override
    protected double targetVolts(int channel, ServerRackBlockEntity rack) {
        busOn = isPowered();
        onBattery = rack.isOnBattery();
        AudioFeed feed = feed();
        boolean hasSignal = feed.music() != null || !feed.voices().isEmpty();
        if (!busOn || !hasSignal || isProtecting(channel))
            return 0;
        return AudioLines.RAIL_VOLTS * gains[channel] / (double) MAX_GAIN_STEPS;
    }

    @Override
    protected StereoRole roleOf(SpeakerBlockEntity speaker, Set<SpeakerBlockEntity> left, Set<SpeakerBlockEntity> right) {
        if (mono || (left.contains(speaker) && right.contains(speaker)))
            return StereoRole.MONO;
        return left.contains(speaker) ? StereoRole.LEFT : StereoRole.RIGHT;
    }

    public boolean isMono() {
        return mono;
    }

    public void setMono(boolean value) {
        mono = value;
    }

    @Override
    protected String statusKey() {
        if (!busOn)
            return "gridaudio.module.status.no_power";
        if (onBattery)
            return "gridaudio.power_amp.battery";
        if (isProtecting(CHANNEL_A) || isProtecting(CHANNEL_B))
            return "gridaudio.module.status.power.protect";
        return mono ? "gridaudio.module.status.power.mono" : "gridaudio.module.status.power.stereo";
    }

    @Override
    protected int[] statusArgs() {
        return new int[]{Math.round(demandWatts(CHANNEL_A)), gainPercent(CHANNEL_A),
                Math.round(demandWatts(CHANNEL_B)), gainPercent(CHANNEL_B)};
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        tag.putBoolean("Mono", mono);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        mono = tag.getBoolean("Mono");
    }
}
