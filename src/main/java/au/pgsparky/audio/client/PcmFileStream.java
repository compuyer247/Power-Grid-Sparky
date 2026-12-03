package au.pgsparky.audio.client;

import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

final class PcmFileStream implements AudioStream {
    static final int MAGIC = 0x47415043;

    private final InputStream in;
    private final AudioFormat format;
    private final int frameBytes;

    PcmFileStream(Path file) throws IOException {
        DataInputStream data = new DataInputStream(new BufferedInputStream(Files.newInputStream(file), 64 * 1024));
        try {
            if (data.readInt() != MAGIC)
                throw new IOException("Not a prepared audio file");
            int rate = data.readInt();
            int channels = data.readInt();
            if (rate <= 0 || channels < 1 || channels > 2)
                throw new IOException("Bad prepared audio header");
            format = new AudioFormat(rate, 16, channels, true, false);
            frameBytes = channels * 2;
            in = data;
        } catch (IOException e) {
            data.close();
            throw e;
        }
    }

    @Override
    public AudioFormat getFormat() {
        return format;
    }

    @Override
    public ByteBuffer read(int size) throws IOException {
        byte[] bytes = in.readNBytes(Math.max(frameBytes, size - size % frameBytes));
        int usable = bytes.length - bytes.length % frameBytes;
        ByteBuffer buffer = BufferUtils.createByteBuffer(usable);
        buffer.put(bytes, 0, usable).flip();
        return buffer;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }
}
