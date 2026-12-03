package au.pgsparky.audio.library;

import com.mojang.brigadier.Command;
import au.pgsparky.audio.GridAudio;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

@EventBusSubscriber(modid = GridAudio.MOD_ID)
public final class MusicLibrary {
    public static final String FOLDER = "pgsparky_music";
    public static final String ANNOUNCEMENTS = "Announcements";
    public static final String LOOSE_FILES_PLAYLIST = "Music";
    public static final long MAX_FILE_BYTES = 64L * 1024 * 1024;

    public record Snapshot(Map<String, List<LibraryTrack>> playlists, List<LibraryTrack> announcements, Map<String, Path> files) {
        public static final Snapshot EMPTY = new Snapshot(Map.of(), List.of(), Map.of());

        public int trackCount() {
            return files.size();
        }
    }

    private record KnownFile(long size, long modified, String hash) {}

    private static final Map<Path, KnownFile> HASHES = new ConcurrentHashMap<>();
    private static volatile Snapshot current = Snapshot.EMPTY;

    public static Snapshot current() {
        return current;
    }

    public static void install(Snapshot snapshot) {
        current = snapshot;
    }

    public static final String LEGACY_FOLDER = "gridaudio_music";

    public static Path folder() {
        Path game = FMLPaths.GAMEDIR.get();
        Path current = game.resolve(FOLDER);
        Path legacy = game.resolve(LEGACY_FOLDER);
        return !Files.isDirectory(current) && Files.isDirectory(legacy) ? legacy : current;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        rescan(snapshot -> GridAudio.LOGGER.info("Music library: {} tracks in {} playlists, {} announcements",
                snapshot.trackCount(), snapshot.playlists().size(), snapshot.announcements().size()));
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        for (String name : new String[]{"sparkymusic", "gridaudio"})
            event.getDispatcher().register(Commands.literal(name)
                    .then(Commands.literal("reload").requires(source -> source.hasPermission(2)).executes(context -> {
                        CommandSourceStack source = context.getSource();
                        source.sendSuccess(() -> Component.literal("Scanning music folder..."), false);
                        rescan(snapshot -> source.getServer().execute(() -> source.sendSuccess(() -> Component.literal(
                                "Music library: " + snapshot.trackCount() + " tracks in " + snapshot.playlists().size()
                                        + " playlists, " + snapshot.announcements().size() + " announcements"), true)));
                        return Command.SINGLE_SUCCESS;
                    })));
    }

    public static void rescan(Consumer<Snapshot> done) {
        CompletableFuture.supplyAsync(() -> {
            Path folder = folder();
            prepareFolder(folder);
            return scan(folder);
        }).whenComplete((snapshot, error) -> {
            if (error != null) {
                GridAudio.LOGGER.error("Could not scan the music folder", error);
                return;
            }
            current = snapshot;
            done.accept(snapshot);
        });
    }

    private static void prepareFolder(Path folder) {
        try {
            Files.createDirectories(folder.resolve(ANNOUNCEMENTS));
            Path readme = folder.resolve("README.txt");
            if (!Files.exists(readme))
                Files.writeString(readme, """
                        Power Grid: Sparky music folder

                        Put .ogg, .mp3 or .wav files here, up to 64 MB each.
                        Each subfolder is a playlist on the DEAS Commercial player.
                        Files in the Announcements folder join its announcement rotation.
                        Name files "Artist - Title.mp3" to show both on the display.

                        After adding files, run /sparkymusic reload or restart the server.
                        Only add music you have the right to use and share with your players.
                        """);
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not prepare the music folder", e);
        }
    }

    public static Snapshot scan(Path folder) {
        Map<String, List<LibraryTrack>> playlists = new LinkedHashMap<>();
        List<LibraryTrack> announcements = new ArrayList<>();
        Map<String, Path> files = new LinkedHashMap<>();

        List<LibraryTrack> loose = readFolder(folder, files);
        if (!loose.isEmpty())
            playlists.put(LOOSE_FILES_PLAYLIST, loose);
        for (Path sub : list(folder)) {
            if (!Files.isDirectory(sub, LinkOption.NOFOLLOW_LINKS))
                continue;
            String name = sub.getFileName().toString();
            List<LibraryTrack> tracks = readFolder(sub, files);
            if (name.equalsIgnoreCase(ANNOUNCEMENTS))
                announcements.addAll(tracks);
            else if (!tracks.isEmpty())
                playlists.put(name, tracks);
        }
        return new Snapshot(Map.copyOf(playlists).isEmpty() ? Map.of() : java.util.Collections.unmodifiableMap(playlists),
                List.copyOf(announcements), Map.copyOf(files));
    }

    private static List<Path> list(Path folder) {
        if (!Files.isDirectory(folder))
            return List.of();
        try (Stream<Path> stream = Files.list(folder)) {
            return stream.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).toList();
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not read {}", folder, e);
            return List.of();
        }
    }

    private static List<LibraryTrack> readFolder(Path folder, Map<String, Path> files) {
        List<LibraryTrack> tracks = new ArrayList<>();
        for (Path file : list(folder)) {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                continue;
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            if (dot <= 0)
                continue;
            String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (!LibraryTrack.isValidExtension(extension))
                continue;
            try {
                long size = Files.size(file);
                if (size > MAX_FILE_BYTES) {
                    GridAudio.LOGGER.warn("Skipping {}: larger than 64 MB", name);
                    continue;
                }
                AudioInfo info = AudioInfo.read(file, extension);
                String hash = hashOf(file, size);
                String base = name.substring(0, dot);
                int split = base.indexOf(" - ");
                String artist = split > 0 ? base.substring(0, split).trim() : "Unknown";
                String title = split > 0 ? base.substring(split + 3).trim() : base;
                tracks.add(new LibraryTrack(hash, extension, size, title, artist, info.lengthTicks()));
                files.put(hash, file);
            } catch (IOException | RuntimeException e) {
                GridAudio.LOGGER.warn("Skipping {}: {}", name, e.getMessage());
            }
        }
        return List.copyOf(tracks);
    }

    private static String hashOf(Path file, long size) throws IOException {
        long modified = Files.getLastModifiedTime(file).toMillis();
        KnownFile known = HASHES.get(file);
        if (known != null && known.size == size && known.modified == modified)
            return known.hash;
        try (InputStream in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-256"))) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
            String hash = HexFormat.of().formatHex(((DigestInputStream) in).getMessageDigest().digest());
            HASHES.put(file, new KnownFile(size, modified, hash));
            return hash;
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private MusicLibrary() {}
}
