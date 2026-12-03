package au.pgsparky.audio.library;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public record AudioInfo(double seconds, int sampleRate, int channels) {
    private static final int OGG_TAIL_BYTES = 256 * 1024;
    private static final int[] MP3_V1_BITRATES = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320};
    private static final int[] MP3_V2_BITRATES = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160};
    private static final int[] MP3_RATES = {44100, 48000, 32000};

    public int lengthTicks() {
        return (int) Math.ceil(seconds * 20);
    }

    public static AudioInfo read(Path file, String extension) throws IOException {
        AudioInfo info = switch (extension) {
            case "ogg" -> readOgg(file);
            case "wav" -> readWav(file);
            case "mp3" -> readMp3(Files.readAllBytes(file));
            default -> throw new IOException("Unsupported format: " + extension);
        };
        if (info.seconds <= 0 || info.sampleRate <= 0 || info.channels < 1 || info.channels > 2)
            throw new IOException("Unsupported audio: " + info);
        return info;
    }

    private static AudioInfo readOgg(Path file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            byte[] head = new byte[(int) Math.min(in.length(), 4096)];
            in.readFully(head);
            if (indexOf(head, "OggS", 0) != 0)
                throw new IOException("Not an Ogg file");
            int vorbis = indexOf(head, "\u0001vorbis", 0);
            if (vorbis < 0)
                throw new IOException("Ogg file is not Vorbis audio");
            ByteBuffer header = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
            int channels = head[vorbis + 11] & 255;
            int rate = header.getInt(vorbis + 12);

            int tailSize = (int) Math.min(in.length(), OGG_TAIL_BYTES);
            byte[] tail = new byte[tailSize];
            in.seek(in.length() - tailSize);
            in.readFully(tail);
            int last = -1;
            for (int at = indexOf(tail, "OggS", 0); at >= 0; at = indexOf(tail, "OggS", at + 4))
                if (at + 14 <= tail.length)
                    last = at;
            if (last < 0)
                throw new IOException("Ogg file has no final page");
            long samples = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN).getLong(last + 6);
            return new AudioInfo(samples / (double) rate, rate, channels);
        }
    }

    private static AudioInfo readWav(Path file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            byte[] riff = new byte[12];
            in.readFully(riff);
            if (indexOf(riff, "RIFF", 0) != 0 || indexOf(riff, "WAVE", 8) != 8)
                throw new IOException("Not a WAV file");
            int channels = 0, rate = 0, byteRate = 0;
            byte[] chunk = new byte[8];
            while (in.getFilePointer() + 8 <= in.length()) {
                in.readFully(chunk);
                String id = new String(chunk, 0, 4, StandardCharsets.US_ASCII);
                long size = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).getInt(4) & 0xFFFFFFFFL;
                if (id.equals("fmt ")) {
                    byte[] fmt = new byte[16];
                    in.readFully(fmt);
                    ByteBuffer b = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN);
                    channels = b.getShort(2);
                    rate = b.getInt(4);
                    byteRate = b.getInt(8);
                    in.seek(in.getFilePointer() + size - 16 + (size & 1));
                } else if (id.equals("data")) {
                    if (byteRate <= 0)
                        throw new IOException("WAV data appears before its format");
                    long available = Math.min(size, in.length() - in.getFilePointer());
                    return new AudioInfo(available / (double) byteRate, rate, channels);
                } else {
                    in.seek(in.getFilePointer() + size + (size & 1));
                }
            }
            throw new IOException("WAV file has no audio data");
        }
    }

    static AudioInfo readMp3(byte[] data) throws IOException {
        int at = 0;
        if (data.length > 10 && data[0] == 'I' && data[1] == 'D' && data[2] == '3')
            at = 10 + ((data[6] & 127) << 21 | (data[7] & 127) << 14 | (data[8] & 127) << 7 | (data[9] & 127));
        long samples = 0;
        int rate = 0, channels = 0, frames = 0;
        while (at + 4 <= data.length) {
            int b1 = data[at + 1] & 255, b2 = data[at + 2] & 255, b3 = data[at + 3] & 255;
            int version = (b1 >> 3) & 3, layer = (b1 >> 1) & 3, bitrateIndex = (b2 >> 4) & 15, rateIndex = (b2 >> 2) & 3;
            if ((data[at] & 255) != 255 || (b1 & 0xE0) != 0xE0 || version == 1 || layer != 1
                    || bitrateIndex == 0 || bitrateIndex == 15 || rateIndex == 3) {
                at++;
                continue;
            }
            boolean mpeg1 = version == 3;
            int frameRate = MP3_RATES[rateIndex] >> (mpeg1 ? 0 : version == 2 ? 1 : 2);
            int bitrate = (mpeg1 ? MP3_V1_BITRATES : MP3_V2_BITRATES)[bitrateIndex] * 1000;
            int frameBytes = (mpeg1 ? 144 : 72) * bitrate / frameRate + ((b2 >> 1) & 1);
            if (frameBytes < 4) {
                at++;
                continue;
            }
            samples += mpeg1 ? 1152 : 576;
            rate = frameRate;
            channels = ((b3 >> 6) & 3) == 3 ? 1 : 2;
            frames++;
            at += frameBytes;
        }
        if (frames == 0)
            throw new IOException("No MP3 audio frames found");
        return new AudioInfo(samples / (double) rate, rate, channels);
    }

    private static int indexOf(byte[] data, String text, int from) {
        byte[] target = text.getBytes(StandardCharsets.ISO_8859_1);
        outer:
        for (int i = from; i + target.length <= data.length; i++) {
            for (int j = 0; j < target.length; j++)
                if (data[i + j] != target[j])
                    continue outer;
            return i;
        }
        return -1;
    }
}
