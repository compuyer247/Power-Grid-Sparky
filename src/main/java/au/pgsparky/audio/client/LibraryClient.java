package au.pgsparky.audio.client;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.mp3.Mp3Decoder;
import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.library.LibraryNetwork;
import au.pgsparky.audio.library.LibraryTrack;
import au.pgsparky.audio.library.MusicLibrary;
import au.pgsparky.audio.voice.PaVoicePlugin;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public final class LibraryClient {
    private static final String CACHE_FOLDER = "pgsparky_audio_cache";
    private static final long RETRY_MILLIS = 30_000;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Grid Audio library");
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<String, Long> REQUESTED = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> READY = new ConcurrentHashMap<>();
    private static final Map<String, Download> DOWNLOADS = new ConcurrentHashMap<>();
    private static final AtomicLong BYTES_PLAYED = new AtomicLong();

    private static final class Download {
        final Path part;
        final OutputStream out;
        final MessageDigest digest;
        final String extension;
        final long total;
        long received;

        Download(String hash, String extension, long total) throws IOException, NoSuchAlgorithmException {
            this.part = cache().resolve(hash + ".part");
            this.out = new BufferedOutputStream(Files.newOutputStream(part));
            this.digest = MessageDigest.getInstance("SHA-256");
            this.extension = extension;
            this.total = total;
        }
    }

    public static Path cache() throws IOException {
        return Files.createDirectories(FMLPaths.GAMEDIR.get().resolve(CACHE_FOLDER));
    }

    private static Path oggFile(String hash) throws IOException {
        return cache().resolve(hash + ".ogg");
    }

    private static Path pcmFile(String hash) throws IOException {
        return cache().resolve(hash + ".pcm");
    }

    public static boolean isReady(String hash) {
        if (READY.containsKey(hash))
            return true;
        try {
            if (Files.exists(oggFile(hash)) || Files.exists(pcmFile(hash))) {
                READY.put(hash, true);
                return true;
            }
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not read the music cache", e);
        }
        return false;
    }

    public static boolean ensure(String hash) {
        if (isReady(hash))
            return true;
        long now = System.currentTimeMillis();
        Long last = REQUESTED.get(hash);
        if (!DOWNLOADS.containsKey(hash) && (last == null || now - last > RETRY_MILLIS)) {
            REQUESTED.put(hash, now);
            PacketDistributor.sendToServer(new LibraryNetwork.TrackRequest(hash));
        }
        return false;
    }

    public static void onChunk(LibraryNetwork.TrackChunk chunk) {
        IO.execute(() -> receive(chunk));
    }

    private static void receive(LibraryNetwork.TrackChunk chunk) {
        String hash = chunk.hash();
        if (!LibraryTrack.isValidHash(hash) || !LibraryTrack.isValidExtension(chunk.extension()) || isReady(hash))
            return;
        if (chunk.total() < 0) {
            abort(hash);
            return;
        }
        try {
            Download download = DOWNLOADS.get(hash);
            if (download == null) {
                if (chunk.offset() != 0 || chunk.total() == 0 || chunk.total() > MusicLibrary.MAX_FILE_BYTES)
                    return;
                download = new Download(hash, chunk.extension(), chunk.total());
                DOWNLOADS.put(hash, download);
            }
            if (chunk.offset() != download.received || chunk.total() != download.total
                    || download.received + chunk.data().length > download.total) {
                abort(hash);
                return;
            }
            download.out.write(chunk.data());
            download.digest.update(chunk.data());
            download.received += chunk.data().length;
            if (download.received == download.total)
                finish(hash, download);
        } catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
            GridAudio.LOGGER.warn("Music download failed", e);
            abort(hash);
        }
    }

    private static void abort(String hash) {
        Download download = DOWNLOADS.remove(hash);
        if (download == null)
            return;
        try {
            download.out.close();
            Files.deleteIfExists(download.part);
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not clean up a failed download", e);
        }
    }

    private static void finish(String hash, Download download) throws IOException {
        DOWNLOADS.remove(hash);
        download.out.close();
        try {
            if (!HexFormat.of().formatHex(download.digest.digest()).equals(hash))
                throw new IOException("Downloaded track failed its integrity check");
            prepare(download.part, hash, download.extension);
            READY.put(hash, true);
        } finally {
            Files.deleteIfExists(download.part);
        }
    }

    public static void prepare(Path source, String hash, String extension) throws IOException {
        if (extension.equals("ogg")) {
            try (JOrbisAudioStream check = new JOrbisAudioStream(new BufferedInputStream(Files.newInputStream(source)))) {
                if (check.getFormat().getChannels() > 2)
                    throw new IOException("Too many audio channels");
            }
        }

        Path temp = cache().resolve(hash + ".tmp");
        try {
            if (extension.equals("ogg")) {
                Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp, oggFile(hash), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return;
            }
            if (extension.equals("mp3"))
                convertMp3(source, temp);
            else
                convertWav(source, temp);
            Files.move(temp, pcmFile(hash), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static DataOutputStream pcmOutput(Path target, int rate, int channels) throws IOException {
        if (rate <= 0 || channels < 1 || channels > 2)
            throw new IOException("Unsupported audio format");
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(target), 64 * 1024));
        out.writeInt(PcmFileStream.MAGIC);
        out.writeInt(rate);
        out.writeInt(channels);
        return out;
    }

    private static void convertWav(Path source, Path target) throws IOException {
        try (AudioInputStream raw = AudioSystem.getAudioInputStream(source.toFile())) {
            AudioFormat in = raw.getFormat();
            AudioFormat pcm = new AudioFormat(in.getSampleRate(), 16, in.getChannels(), true, false);
            try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm, raw);
                 DataOutputStream out = pcmOutput(target, (int) in.getSampleRate(), in.getChannels())) {
                converted.transferTo(out);
            }
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new IOException("Unsupported WAV file", e);
        }
    }

    private static void convertMp3(Path source, Path target) throws IOException {
        if (!ModList.get().isLoaded("voicechat"))
            throw new IOException("MP3 tracks need Simple Voice Chat installed; use OGG or WAV without it");
        Mp3Support.convert(source, target);
    }

    private static final class Mp3Support {
        static void convert(Path source, Path target) throws IOException {
            convertWithVoiceChat(source, target);
        }
    }

    private static void convertWithVoiceChat(Path source, Path target) throws IOException {
        VoicechatApi api = PaVoicePlugin.api();
        if (api == null)
            throw new IOException("Simple Voice Chat is not ready to decode MP3");
        try (InputStream in = new BufferedInputStream(Files.newInputStream(source))) {
            Mp3Decoder decoder = api.createMp3Decoder(in);
            if (decoder == null)
                throw new IOException("MP3 decoder is not available on this system");
            short[] samples = decoder.decode();
            AudioFormat format = decoder.getAudioFormat();
            try (DataOutputStream out = pcmOutput(target, (int) format.getSampleRate(), format.getChannels())) {
                ByteBuffer block = ByteBuffer.allocate(64 * 1024).order(ByteOrder.LITTLE_ENDIAN);
                for (short sample : samples) {
                    if (block.remaining() < 2) {
                        out.write(block.array(), 0, block.position());
                        block.clear();
                    }
                    block.putShort(sample);
                }
                out.write(block.array(), 0, block.position());
            }
        }
    }

    public static AudioStream open(String hash) {
        try {
            Path ogg = oggFile(hash);
            AudioStream stream = Files.exists(ogg)
                    ? new JOrbisAudioStream(new BufferedInputStream(Files.newInputStream(ogg)))
                    : new PcmFileStream(pcmFile(hash));
            return new AudioStream() {
                @Override
                public AudioFormat getFormat() {
                    return stream.getFormat();
                }

                @Override
                public ByteBuffer read(int size) throws IOException {
                    ByteBuffer data = stream.read(size);
                    if (data != null)
                        BYTES_PLAYED.addAndGet(data.remaining());
                    return data;
                }

                @Override
                public void close() throws IOException {
                    stream.close();
                }
            };
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static long bytesPlayed() {
        return BYTES_PLAYED.get();
    }

    private LibraryClient() {}
}
