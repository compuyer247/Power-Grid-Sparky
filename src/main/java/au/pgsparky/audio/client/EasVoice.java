package au.pgsparky.audio.client;

import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.audio.AudioPlayer;
import com.sun.speech.freetts.en.us.cmu_us_kal.KevinVoiceDirectory;
import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.eas.EasSequence;
import au.pgsparky.audio.eas.SpokenText;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class EasVoice {
    private static final float WORDS_PER_MINUTE = 128f;
    private static final float PITCH_HZ = 92f;
    private static final ExecutorService SPEECH = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Grid Audio EAS voice");
        thread.setDaemon(true);
        return thread;
    });
    private static Voice voice;
    private static boolean unavailable;

    public static void warmUp() {
        SPEECH.execute(EasVoice::voice);
    }

    public static CompletableFuture<short[]> speak(String text) {
        return CompletableFuture.supplyAsync(() -> synthesize(text), SPEECH);
    }

    private static Voice voice() {
        if (voice == null && !unavailable) {
            try {
                for (Voice candidate : new KevinVoiceDirectory().getVoices())
                    if (candidate.getName().equals("kevin16"))
                        voice = candidate;
                if (voice == null)
                    throw new IllegalStateException("kevin16 voice is missing");
                voice.allocate();
                voice.setRate(WORDS_PER_MINUTE);
                voice.setPitch(PITCH_HZ);
            } catch (Throwable error) {
                unavailable = true;
                voice = null;
                GridAudio.LOGGER.warn("EAS voice could not be loaded; alerts will play without speech", error);
            }
        }
        return voice;
    }

    private static short[] synthesize(String text) {
        Voice v = voice();
        if (v == null)
            return new short[0];
        Capture capture = new Capture();
        v.setAudioPlayer(capture);

        v.speak(SpokenText.of(text));
        return resample(capture.samples(), (int) capture.format.getSampleRate(), EasSequence.SAMPLE_RATE);
    }

    static short[] resample(short[] in, int from, int to) {
        if (from == to || in.length == 0)
            return in;
        int length = (int) ((long) in.length * to / from);
        short[] out = new short[length];
        double step = from / (double) to;
        for (int i = 0; i < length; i++) {
            double pos = i * step;
            int a = (int) pos;
            int b = Math.min(a + 1, in.length - 1);
            double frac = pos - a;
            out[i] = (short) Math.round(in[a] * (1 - frac) + in[b] * frac);
        }
        return out;
    }

    private static final class Capture implements AudioPlayer {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private AudioFormat format = new AudioFormat(16000, 16, 1, true, true);
        private float volume = 1f;

        short[] samples() {
            ByteBuffer buffer = ByteBuffer.wrap(bytes.toByteArray()).order(format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
            short[] out = new short[buffer.remaining() / 2];
            for (int i = 0; i < out.length; i++)
                out[i] = buffer.getShort();
            return out;
        }

        @Override public void setAudioFormat(AudioFormat format) { this.format = format; }
        @Override public AudioFormat getAudioFormat() { return format; }
        @Override public void pause() {}
        @Override public void resume() {}
        @Override public void reset() {}
        @Override public boolean drain() { return true; }
        @Override public void begin(int size) {}
        @Override public boolean end() { return true; }
        @Override public void cancel() {}
        @Override public void close() {}
        @Override public float getVolume() { return volume; }
        @Override public void setVolume(float volume) { this.volume = volume; }
        @Override public long getTime() { return 0; }
        @Override public void resetTime() {}
        @Override public void startFirstSampleTimer() {}
        @Override public boolean write(byte[] audio) { return write(audio, 0, audio.length); }

        @Override
        public boolean write(byte[] audio, int offset, int size) {
            bytes.write(audio, offset, size);
            return true;
        }

        @Override public void showMetrics() {}
    }

    private EasVoice() {}
}
