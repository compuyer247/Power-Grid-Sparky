package au.pgsparky.audio.client;

import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

public final class SeekingStream implements AudioStream {
    private static final int SKIP_CHUNK = 65536;
    private static volatile double lastSeekSeconds;

    private final AudioStream source;
    private long bytesToSkip;

    public SeekingStream(AudioStream source, double seconds) {
        this.source = source;
        lastSeekSeconds = seconds;
        AudioFormat format = source.getFormat();
        int frameBytes = format.getChannels() * format.getSampleSizeInBits() / 8;
        this.bytesToSkip = (long) (seconds * format.getSampleRate()) * frameBytes;
    }

    public static double lastSeekSeconds() {
        return lastSeekSeconds;
    }

    @Override
    public AudioFormat getFormat() {
        return source.getFormat();
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        while (bytesToSkip > 0) {
            ByteBuffer skipped = source.read((int) Math.min(bytesToSkip, SKIP_CHUNK));
            if (skipped == null || !skipped.hasRemaining()) {
                bytesToSkip = 0;
                return skipped;
            }
            int available = skipped.remaining();
            if (available > bytesToSkip) {
                skipped.position(skipped.position() + (int) bytesToSkip);
                bytesToSkip = 0;
                return skipped;
            }
            bytesToSkip -= available;
        }
        return source.read(size);
    }

    @Override
    public void close() throws IOException {
        source.close();
    }
}
