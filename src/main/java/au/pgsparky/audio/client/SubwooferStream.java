package au.pgsparky.audio.client;

import au.pgsparky.audio.audio.LowPassFilter;
import net.minecraft.client.sounds.AudioStream;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.atomic.AtomicLong;

public final class SubwooferStream implements AudioStream {
    public static final double CROSSOVER_HZ = 120;
    private static final AtomicLong BYTES_FILTERED = new AtomicLong();

    private final AudioStream source;
    private final ByteOrder order;
    @Nullable private final LowPassFilter filter;

    public SubwooferStream(AudioStream source) {
        this.source = source;
        AudioFormat format = source.getFormat();
        this.order = format.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN;
        boolean pcm16 = format.getSampleSizeInBits() == 16 && AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding());
        this.filter = pcm16 ? new LowPassFilter(format.getSampleRate(), CROSSOVER_HZ, format.getChannels()) : null;
    }

    public static long bytesFiltered() {
        return BYTES_FILTERED.get();
    }

    @Override
    public AudioFormat getFormat() {
        return source.getFormat();
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        ByteBuffer data = source.read(size);
        if (data == null || filter == null)
            return data;
        if (data.isReadOnly()) {
            ByteBuffer copy = BufferUtils.createByteBuffer(data.remaining());
            copy.put(data.duplicate()).flip();
            data = copy;
        }
        BYTES_FILTERED.addAndGet(data.remaining());
        filter.processPcm16(data, order);
        return data;
    }

    @Override
    public void close() throws IOException {
        source.close();
    }
}
