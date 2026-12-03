package au.pgsparky.audio.rack;

import au.pgsparky.audio.audio.StereoRole;
import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioProgram;
import au.pgsparky.audio.content.SpeakerBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import java.util.List;
import java.util.Set;

public abstract class AmpModule extends RackModule implements KnobPanel {
    protected abstract List<Knob> levelKnobs();

    @Override
    public List<Knob> knobs() {
        return levelKnobs();
    }

    @Override
    public float knobPosition(int knob) {
        return gains[knob] / (float) MAX_GAIN_STEPS;
    }

    @Override
    public net.minecraft.network.chat.Component turnKnob(int knob, int steps) {
        adjustGain(knob, steps);
        String key = channels == 1 ? "gridaudio.knob.gain" : knob == 0 ? "gridaudio.knob.gain_a" : "gridaudio.knob.gain_b";
        return net.minecraft.network.chat.Component.translatable(key, gainPercent(knob));
    }

    public static final int MAX_GAIN_STEPS = 10;

    public static final float MAX_BOOST = 2.5f;
    private static final int PROTECT_TICKS = 100;

    private final int channels;
    private final int[] protectTicks;
    private final double[] volts;
    private final float[] watts;
    protected final int[] gains;
    private int audioIn = ServerRackBlockEntity.NONE;

    @org.jetbrains.annotations.Nullable AudioProgram fedProgram;
    Set<SpeakerBlockEntity> fedSpeakers = Set.of();
    private AudioFeed feed = AudioFeed.EMPTY;

    protected AmpModule(ModuleType type, int channels) {
        super(type);
        this.channels = channels;
        protectTicks = new int[channels];
        volts = new double[channels];
        watts = new float[channels];
        gains = new int[channels];
        java.util.Arrays.fill(gains, MAX_GAIN_STEPS);
    }

    public abstract float outputOhms();

    public abstract double tripAmps();

    protected abstract double targetVolts(int channel, ServerRackBlockEntity rack);

    protected boolean blocksVoice(ServerRackBlockEntity rack) {
        return false;
    }

    protected StereoRole roleOf(SpeakerBlockEntity speaker, Set<SpeakerBlockEntity> first, Set<SpeakerBlockEntity> second) {
        return StereoRole.MONO;
    }

    public int channels() {
        return channels;
    }

    public float boost() {
        if (feed.music() == null)
            return 1f;
        return Math.max(1f, Math.min(MAX_BOOST, feed.musicGain()));
    }

    public float demandWatts(int channel) {
        float b = boost();
        return watts[channel] * b * b;
    }

    protected boolean overloaded(int channel, double volts, double amps) {
        return amps * boost() > tripAmps();
    }

    public float clip(int channel) {
        return 1f;
    }

    final void updateChannel(int channel, double amps, ServerRackBlockEntity rack) {
        if (volts[channel] > 0 && overloaded(channel, volts[channel], amps))
            protectTicks[channel] = PROTECT_TICKS;
        else if (protectTicks[channel] > 0)
            protectTicks[channel]--;
        volts[channel] = targetVolts(channel, rack);
        watts[channel] = (float) (volts[channel] * amps);
    }

    public double channelVolts(int channel) {
        return volts[channel];
    }

    public float channelWatts(int channel) {
        return watts[channel];
    }

    public float totalWatts() {
        float total = 0f;
        for (int c = 0; c < channels; c++)
            total += demandWatts(c);
        return total;
    }

    public boolean isProtecting(int channel) {
        return protectTicks[channel] > 0;
    }

    protected boolean anyLive() {
        for (double v : volts)
            if (v > 0)
                return true;
        return false;
    }

    public int audioIn() {
        return audioIn;
    }

    public void setAudioIn(int source) {
        audioIn = source;
    }

    public AudioFeed feed() {
        return feed;
    }

    void setFeed(AudioFeed value) {
        feed = value;
    }

    protected abstract double ratedVolts();

    @Override
    public Meter meter() {
        if (feed.music() == null || !anyLive())
            return null;
        float boost = Math.min(2f, feed.musicGain());
        float a = (float) Math.min(1, volts[0] / ratedVolts()) * boost;
        float b = channels > 1 ? (float) Math.min(1, volts[1] / ratedVolts()) * boost : a;
        AudioProgram program = feed.music();
        return new Meter(program.sound(), program.session(), program.startTime(), a, b);
    }

    public int gainPercent(int channel) {
        return gains[channel] * 100 / MAX_GAIN_STEPS;
    }

    public void setGainSteps(int channel, int steps) {
        gains[channel] = Math.clamp(steps, 0, MAX_GAIN_STEPS);
    }

    public void adjustGain(int channel, int delta) {
        setGainSteps(channel, gains[channel] + delta);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("AudioIn", audioIn);
        tag.putIntArray("Gains", gains.clone());
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("AudioIn"))
            audioIn = tag.getInt("AudioIn");
        int[] saved = tag.getIntArray("Gains");
        if (saved.length == channels)
            for (int i = 0; i < channels; i++)
                gains[i] = Math.clamp(saved[i], 0, MAX_GAIN_STEPS);
    }
}
