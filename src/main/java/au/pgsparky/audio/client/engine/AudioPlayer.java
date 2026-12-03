package au.pgsparky.audio.client.engine;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.client.SeekingStream;
import net.minecraft.Util;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

final class AudioPlayer {
    private static final double RING_SECONDS = 8;
    private static final double DECODE_AHEAD_SECONDS = 2;
    private static final long DECODE_BUDGET_NANOS = 4_000_000;

    final PlayerKey key;
    private final boolean startOnReady;
    private final CompletableFuture<Opened> opening;
    @Nullable private Opened opened;
    private boolean failed;
    private boolean eof;
    private short[] ring = new short[0];
    private int capacityFrames;
    private long decodedEnd;

    private double anchorSeconds;
    private long anchorNanos;
    private long pausedAt = -1;
    long unusedSince = -1;

    private record Opened(AudioStream stream, int rate, int channels, ByteOrder order, long startFrame, @Nullable ByteBuffer first) {}

    AudioPlayer(PlayerKey key, Supplier<CompletableFuture<AudioStream>> source, double startSeconds, long nowNanos) {
        this.key = key;
        this.startOnReady = Double.isNaN(startSeconds);

        this.anchorSeconds = startOnReady ? 0 : startSeconds;
        this.anchorNanos = nowNanos;

        this.opening = source.get().thenApplyAsync(stream -> {
            AudioFormat format = stream.getFormat();
            int rate = (int) format.getSampleRate();
            int channels = format.getChannels();
            ByteOrder order = format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN;
            if (format.getSampleSizeInBits() != 16 || channels < 1 || channels > 2)
                throw new IllegalStateException("Unsupported audio format " + format);
            double seek = startOnReady ? 0 : clockSeconds(System.nanoTime());
            if (seek <= 0.05)
                return new Opened(stream, rate, channels, order, 0, null);
            SeekingStream seeking = new SeekingStream(stream, seek);
            try {
                return new Opened(seeking, rate, channels, order, (long) (seek * rate), seeking.read(16384));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, Util.backgroundExecutor());
    }

    boolean update(long now) {
        if (failed)
            return false;
        if (opened == null) {
            if (!opening.isDone())
                return true;
            try {
                opened = opening.join();
            } catch (RuntimeException e) {
                GridAudio.LOGGER.warn("Could not open audio {}", key.sound(), e);
                failed = true;
                return false;
            }
            if (startOnReady) {
                anchorSeconds = 0;
                anchorNanos = now;
                if (pausedAt >= 0)
                    pausedAt = now;
            }
            capacityFrames = (int) (opened.rate * RING_SECONDS);
            ring = new short[capacityFrames * opened.channels];
            decodedEnd = opened.startFrame;
            if (opened.first != null)
                append(opened.first);
        }
        decode(clockFrame(now) + (long) (opened.rate * DECODE_AHEAD_SECONDS), now);
        return true;
    }

    private void decode(long untilFrame, long now) {
        while (!eof && decodedEnd < untilFrame && System.nanoTime() - now < DECODE_BUDGET_NANOS) {
            ByteBuffer data;
            try {
                data = opened.stream.read(16384);
            } catch (IOException e) {
                GridAudio.LOGGER.warn("Audio decoding stopped for {}", key.sound(), e);
                data = null;
            }
            if (data == null || !data.hasRemaining())
                eof = true;
            else
                append(data);
        }
    }

    private void append(ByteBuffer data) {
        ByteBuffer view = data.duplicate().order(opened.order);
        int channels = opened.channels;
        while (view.remaining() >= channels * 2) {
            int base = (int) (decodedEnd % capacityFrames) * channels;
            for (int c = 0; c < channels; c++)
                ring[base + c] = view.getShort();
            decodedEnd++;
        }
    }

    private volatile float levelA;
    private volatile float levelB;

    void measure(long now) {
        float a = 0, b = 0;
        if (opened != null) {
            long end = clockFrame(now);
            int window = opened.rate / 20;
            long start = end - window;
            if (start >= 0 && available(start) >= window) {
                int channels = opened.channels;
                double sumA = 0, sumB = 0;
                for (long f = start; f < end; f++) {
                    int base = (int) (f % capacityFrames) * channels;
                    double l = ring[base] / 32768.0, r = channels > 1 ? ring[base + 1] / 32768.0 : l;
                    sumA += l * l;
                    sumB += r * r;
                }
                a = (float) Math.sqrt(sumA / window);
                b = (float) Math.sqrt(sumB / window);
            }
        }
        levelA = a;
        levelB = b;
    }

    float levelA() {
        return levelA;
    }

    float levelB() {
        return levelB;
    }

    boolean isReady() {
        return opened != null;
    }

    int rate() {
        return opened.rate;
    }

    int channels() {
        return opened.channels;
    }

    boolean finishedAt(long frame) {
        return eof && frame >= decodedEnd;
    }

    int available(long frame) {
        if (opened == null || frame < decodedEnd - capacityFrames)
            return 0;
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, decodedEnd - frame));
    }

    void copy(long frame, int frames, ByteBuffer out) {
        int channels = opened.channels;
        for (long f = frame; f < frame + frames; f++) {
            int base = (int) (f % capacityFrames) * channels;
            for (int c = 0; c < channels; c++)
                out.putShort(ring[base + c]);
        }
    }

    double clockSeconds(long now) {
        long end = pausedAt >= 0 ? pausedAt : now;
        return anchorSeconds + (end - anchorNanos) / 1e9;
    }

    long clockFrame(long now) {
        return (long) (clockSeconds(now) * opened.rate);
    }

    void setPaused(boolean paused, long now) {
        if (paused && pausedAt < 0) {
            pausedAt = now;
        } else if (!paused && pausedAt >= 0) {
            anchorNanos += now - pausedAt;
            pausedAt = -1;
        }
    }

    boolean reanchor(double worldSeconds, long specNanos) {
        if (Double.isNaN(worldSeconds) || pausedAt >= 0)
            return false;
        if (Math.abs(clockSeconds(specNanos) - worldSeconds) < 1.5)
            return false;
        anchorSeconds = worldSeconds;
        anchorNanos = specNanos;
        return true;
    }

    void close() {
        opening.thenAccept(o -> {
            try {
                o.stream.close();
            } catch (IOException ignored) {
            }
        });
    }
}
