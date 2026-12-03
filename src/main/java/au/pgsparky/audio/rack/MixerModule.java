package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioProgram;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MixerModule extends RackModule implements KnobPanel {
    private static final List<Knob> KNOBS = List.of(new Knob(62, 26, 11), new Knob(98, 26, 11), new Knob(134, 26, 11), new Knob(170, 26, 11));

    @Override
    public List<Knob> knobs() {
        return KNOBS;
    }

    @Override
    public float knobPosition(int knob) {
        return faders[knob] / (float) MAX_FADER;
    }

    @Override
    public Component turnKnob(int knob, int steps) {
        setFader(knob, faders[knob] + steps);
        return Component.translatable("gridaudio.knob.mixer", knob + 1, faderPercent(knob));
    }

    public static final int CHANNELS = 4;

    public static final int EAS_CHANNEL = CHANNELS;

    public static final int UNITY = 4;
    public static final int MAX_FADER = 8;
    public static final int PERCENT_PER_STEP = 25;

    public static final int EAS_LEVEL_MIN = 75;
    public static final int EAS_LEVEL_MAX = 250;
    public static final int EAS_LEVEL_DEFAULT = 100;

    public static final float DUCK_GAIN = 0.3f;

    private final int[] faders = {UNITY, UNITY, UNITY, UNITY};
    private final int[] inputs = {ServerRackBlockEntity.NONE, ServerRackBlockEntity.NONE,
            ServerRackBlockEntity.NONE, ServerRackBlockEntity.NONE};
    private int easInput = ServerRackBlockEntity.NONE;
    private int easLevel = EAS_LEVEL_DEFAULT;
    private boolean powered;
    private boolean easLive;

    public MixerModule() {
        super(ModuleType.MIXER);
    }

    @Override
    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean nowPowered) {
        powered = nowPowered;
    }

    public AudioFeed feed(ServerRackBlockEntity rack, int depth) {
        if (!powered)
            return AudioFeed.EMPTY;

        AudioFeed eas = easInput == ServerRackBlockEntity.NONE ? AudioFeed.EMPTY : rack.feedFrom(easInput, depth + 1);
        easLive = eas.music() != null && eas.emergency();
        if (easLive)
            return new AudioFeed(eas.music(), easLevel / 100f, Map.of(), true);

        AudioProgram music = null;
        float musicGain = 0f;
        boolean emergency = false;
        Map<UUID, Float> voices = new HashMap<>();
        for (int channel = 0; channel < CHANNELS; channel++) {
            float gain = faderGain(channel);
            if (gain <= 0f || inputs[channel] == ServerRackBlockEntity.NONE)
                continue;
            AudioFeed in = rack.feedFrom(inputs[channel], depth + 1);
            float channelMusic = in.musicGain() * gain;
            if (in.music() != null && channelMusic > musicGain) {
                music = in.music();
                musicGain = channelMusic;
                emergency = in.emergency();
            }
            in.voices().forEach((talker, level) -> voices.merge(talker, level * gain, Math::max));
        }
        if (!voices.isEmpty())
            musicGain *= DUCK_GAIN;
        return new AudioFeed(music, musicGain, voices, emergency);
    }

    public float faderGain(int channel) {
        return faders[channel] / (float) UNITY;
    }

    public boolean isEasLive() {
        return easLive;
    }

    @Override
    public boolean isAudioSource() {
        return true;
    }

    @Override
    public AudioFeed sourceFeed(ServerRackBlockEntity rack, int depth) {
        return feed(rack, depth);
    }

    public int input(int channel) {
        return inputs[channel];
    }

    public void setInput(int channel, int source) {
        inputs[channel] = source;
    }

    public int easInput() {
        return easInput;
    }

    public void setEasInput(int source) {
        easInput = source;
    }

    public int easLevel() {
        return easLevel;
    }

    public void setEasLevel(int percent) {
        easLevel = Math.clamp(percent, EAS_LEVEL_MIN, EAS_LEVEL_MAX);
    }

    public int fader(int channel) {
        return faders[channel];
    }

    public int faderPercent(int channel) {
        return faders[channel] * PERCENT_PER_STEP;
    }

    public void setFader(int channel, int value) {
        faders[channel] = Math.clamp(value, 0, MAX_FADER);
    }

    void clearSource(int source) {
        for (int i = 0; i < CHANNELS; i++)
            if (inputs[i] == source)
                inputs[i] = ServerRackBlockEntity.NONE;
        if (easInput == source)
            easInput = ServerRackBlockEntity.NONE;
    }

    @Override
    protected String statusKey() {
        if (!powered)
            return "gridaudio.module.status.no_power";
        return easLive ? "gridaudio.module.status.mixer.eas" : "gridaudio.module.status.mixer";
    }

    @Override
    protected int[] statusArgs() {
        return Arrays.stream(faders).map(f -> f * PERCENT_PER_STEP).toArray();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putIntArray("Faders", faders.clone());
        tag.putIntArray("Inputs", inputs.clone());
        tag.putInt("EasInput", easInput);
        tag.putInt("EasLevel", easLevel);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        int[] savedFaders = tag.getIntArray("Faders");
        int[] savedInputs = tag.getIntArray("Inputs");
        if (savedFaders.length == CHANNELS)
            for (int i = 0; i < CHANNELS; i++)
                faders[i] = Math.clamp(savedFaders[i], 0, MAX_FADER);
        if (savedInputs.length == CHANNELS)
            System.arraycopy(savedInputs, 0, inputs, 0, CHANNELS);
        easInput = tag.contains("EasInput") ? tag.getInt("EasInput") : ServerRackBlockEntity.NONE;
        easLevel = tag.contains("EasLevel") ? Math.clamp(tag.getInt("EasLevel"), EAS_LEVEL_MIN, EAS_LEVEL_MAX) : EAS_LEVEL_DEFAULT;
    }
}
