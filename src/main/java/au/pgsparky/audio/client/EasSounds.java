package au.pgsparky.audio.client;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.eas.EasAlert;
import au.pgsparky.audio.eas.EasMessage;
import au.pgsparky.audio.eas.EasSequence;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

public final class EasSounds {
    private static final AudioFormat FORMAT = new AudioFormat(EasSequence.SAMPLE_RATE, 16, 1, true, false);
    private static final AtomicLong BYTES_STREAMED = new AtomicLong();

    private static final double FIRE_REPEAT_GAP_SECONDS = 3;
    private static final int CACHE_SIZE = 8;
    private static final Map<ResourceLocation, CompletableFuture<EasSequence.Rendered>> RENDERED = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ResourceLocation, CompletableFuture<EasSequence.Rendered>> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    public static Sound sound(ResourceLocation id) {
        return sound(id, 16);
    }

    public static Sound sound(ResourceLocation id, int attenuationDistance) {
        return new Sound(id, ConstantFloat.of(1f), ConstantFloat.of(1f), 1, Sound.Type.FILE, true, false, attenuationDistance);
    }

    public static WeighedSoundEvents events(ResourceLocation id) {
        return new WeighedSoundEvents(id, null);
    }

    public static CompletableFuture<EasSequence.Rendered> render(EasMessage message) {
        synchronized (RENDERED) {
            return RENDERED.computeIfAbsent(message.sound(), id -> EasVoice.speak(message.script())
                    .exceptionally(error -> {
                        GridAudio.LOGGER.warn("EAS speech failed; playing tones only", error);
                        return new short[0];
                    })
                    .thenApply(voice -> {
                        lastVoiceSeconds = voice.length / (double) EasSequence.SAMPLE_RATE;
                        return EasSequence.render(message, voice);
                    }));
        }
    }

    private static volatile double lastVoiceSeconds;

    public static double lastVoiceSeconds() {
        return lastVoiceSeconds;
    }

    public static CompletableFuture<AudioStream> stream(EasMessage message) {
        boolean repeat = message.event().kind() == EasAlert.FIRE;
        return render(message).thenApply(rendered -> new BroadcastStream(rendered.pcm(), repeat));
    }

    public static long bytesStreamed() {
        return BYTES_STREAMED.get();
    }

    private static final class BroadcastStream implements AudioStream {
        private final short[] pcm;
        private final int gap;
        private final boolean repeat;
        private long position;

        BroadcastStream(short[] pcm, boolean repeat) {
            this.pcm = pcm;
            this.repeat = repeat;
            this.gap = (int) (FIRE_REPEAT_GAP_SECONDS * EasSequence.SAMPLE_RATE);
        }

        @Override
        public AudioFormat getFormat() {
            return FORMAT;
        }

        @Override
        public ByteBuffer read(int size) {
            int period = pcm.length + gap;
            int samples = size / 2;
            if (!repeat)
                samples = (int) Math.min(samples, Math.max(0, pcm.length - position));
            ByteBuffer buffer = BufferUtils.createByteBuffer(samples * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < samples; i++) {
                int at = (int) ((position++) % period);
                buffer.putShort(at < pcm.length ? pcm[at] : 0);
            }
            buffer.flip();
            BYTES_STREAMED.addAndGet(samples * 2L);
            return buffer;
        }

        @Override
        public void close() {
        }
    }

    private EasSounds() {}
}
