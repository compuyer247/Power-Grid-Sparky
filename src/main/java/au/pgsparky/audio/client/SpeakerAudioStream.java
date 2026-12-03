package au.pgsparky.audio.client;

import au.pgsparky.audio.audio.StereoProcessor;
import au.pgsparky.audio.audio.StereoRole;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicLong;

public final class SpeakerAudioStream implements AudioStream {
    private static final AtomicLong BYTES_ROUTED = new AtomicLong();

    private final AudioStream source;
    private final AudioFormat format;
    private final ByteOrder order;
    private final int channels;
    private final StereoProcessor processor;

    private SpeakerAudioStream(AudioStream source, StereoRole role) {
        this.source = source;
        AudioFormat in = source.getFormat();
        this.channels = in.getChannels();
        this.order = in.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN;
        this.format = new AudioFormat(in.getSampleRate(), 16, 1, true, in.isBigEndian());
        this.processor = new StereoProcessor(role, channels, (int) in.getSampleRate());
    }

    public static AudioStream wrap(AudioStream source, StereoRole role) {
        AudioFormat format = source.getFormat();
        boolean pcm16 = format.getSampleSizeInBits() == 16 && AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding());
        if (!pcm16 || (format.getChannels() == 1 && role == StereoRole.MONO))
            return source;
        return new SpeakerAudioStream(source, role);
    }

    public static long bytesRouted() {
        return BYTES_ROUTED.get();
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        ByteBuffer in = source.read(size * channels);
        if (in == null)
            return null;
        ByteBuffer out = BufferUtils.createByteBuffer(in.remaining() / channels + 2);
        processor.process(in, order, out);
        out.flip();
        BYTES_ROUTED.addAndGet(out.remaining());
        return out;
    }

    @Override
    public void close() throws IOException {
        source.close();
    }
}
