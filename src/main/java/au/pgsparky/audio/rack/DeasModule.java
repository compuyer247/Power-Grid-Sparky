package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioProgram;
import au.pgsparky.audio.library.LibraryTrack;
import au.pgsparky.audio.library.MusicLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DeasModule extends RackModule {
    public static final int PLAYLISTS = 4;
    public static final int TRACKS_PER_PLAYLIST = 12;
    public static final int MAX_ANNOUNCEMENTS = 6;
    public static final int MAX_VOLUME = 10;
    public static final int MAX_FREQUENCY = 9;
    public static final int BOOT_TICKS = 240;
    private static final int DEFAULT_MUSIC_VOLUME = 7;
    private static final int DEFAULT_ANNOUNCEMENT_VOLUME = 9;
    private static final int DEFAULT_FREQUENCY = 3;

    public enum Button {
        POWER, PREVIOUS, PAUSE, NEXT, ANNOUNCE, VOLUME_UP, VOLUME_DOWN,
        PLAYLIST_PREVIOUS, PLAYLIST_NEXT, LOAD_TARGET, ANNOUNCE_FREQUENCY, EJECT;

        @Nullable
        public static Button byId(int id) {
            Button[] values = values();
            return id >= 0 && id < values.length ? values[id] : null;
        }
    }

    private static final Map<Button, int[]> PANEL = Map.of(
            Button.POWER, new int[]{20, 74, 46, 106},
            Button.PREVIOUS, new int[]{52, 88, 78, 116},
            Button.PAUSE, new int[]{82, 88, 108, 116},
            Button.NEXT, new int[]{112, 88, 138, 116},
            Button.ANNOUNCE, new int[]{144, 88, 172, 116},
            Button.VOLUME_DOWN, new int[]{176, 88, 190, 116},
            Button.VOLUME_UP, new int[]{192, 88, 206, 116});

    private final List<List<ItemStack>> playlists = new ArrayList<>();
    private final List<ItemStack> announcements = new ArrayList<>();

    private boolean on = true;
    private boolean running;
    private boolean alarm;
    private boolean alarmLatched;
    private boolean paused;
    private boolean started;
    private boolean announcementPlaying;
    private boolean forcedInterruptedMusic;
    private boolean loadToAnnouncements;
    private boolean userPickedPlaylist;
    private int playlist;
    @Nullable private String libraryPlaylist;
    private int track;
    private int announcement;
    private int lastAnnouncement = -1;
    private int songsSinceAnnouncement;
    private int frequency = DEFAULT_FREQUENCY;
    private int musicVolume = DEFAULT_MUSIC_VOLUME;
    private int announcementVolume = DEFAULT_ANNOUNCEMENT_VOLUME;
    private int session;
    private long bootStart;
    private long startTime;

    private long leadUntil;
    private int pausedTicks;

    private int resumeTicks;

    private int libraryTrackCount;
    private int libraryAnnouncementCount;
    private String nowHash = "";
    private String nowTitle = "";
    private String nowArtist = "";
    private int nowLength;

    public DeasModule() {
        super(ModuleType.DEAS);
        for (int i = 0; i < PLAYLISTS; i++)
            playlists.add(new ArrayList<>());
    }

    @Nullable
    public static Button buttonAt(double u, double v) {
        for (Map.Entry<Button, int[]> entry : PANEL.entrySet()) {
            int[] r = entry.getValue();
            if (u >= r[0] && u <= r[2] && v >= r[1] && v <= r[3])
                return entry.getKey();
        }
        return null;
    }

    @Override
    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean bus) {
        meterLevel = level;
        long now = level.getGameTime();
        followLibrary(now);
        boolean shouldRun = bus && on;
        if (shouldRun && !running) {
            running = true;
            started = false;
            bootStart = now;
            resetForBoot();
        } else if (!shouldRun && running) {
            rememberPlace(now);
            running = false;
            started = false;
            session++;
        }
        alarm = rack.isFireInput() || rack.isEmergencyLive();
        if (!running || isBooting(now))
            return;

        if (alarm) {
            if (!alarmLatched) {
                alarmLatched = true;
                session++;
            }
            return;
        }
        if (alarmLatched || !started) {
            boolean resuming = !started && !alarmLatched;
            alarmLatched = false;
            started = true;
            startTrack(now);
            if (resuming)
                pickUpPlace(level);
        }
        if (paused)
            return;

        int length = currentLength(level);
        if (length > 0 && now - startTime >= length)
            advance(level, now);
        refreshNowPlaying();
    }

    private void followLibrary(long now) {
        MusicLibrary.Snapshot library = MusicLibrary.current();
        if (libraryPlaylist != null && !library.playlists().containsKey(libraryPlaylist)) {
            libraryPlaylist = null;
            track = 0;
            if (started)
                startTrack(now);
        }
        boolean noDiscs = playlists.stream().allMatch(List::isEmpty);
        if (!userPickedPlaylist && libraryPlaylist == null && noDiscs && !library.playlists().isEmpty()) {
            libraryPlaylist = library.playlists().keySet().iterator().next();
            track = 0;
            if (started)
                startTrack(now);
        }
        if (announcementPlaying && announcement >= announcements.size() + library.announcements().size()) {
            announcementPlaying = false;
            forcedInterruptedMusic = false;
            if (started)
                startTrack(now);
        }
        refreshNowPlaying();
    }

    private void refreshNowPlaying() {
        MusicLibrary.Snapshot library = MusicLibrary.current();
        libraryTrackCount = libraryPlaylist == null ? 0 : library.playlists().getOrDefault(libraryPlaylist, List.of()).size();
        libraryAnnouncementCount = library.announcements().size();
        LibraryTrack current = currentLibraryTrack();
        nowHash = current == null ? "" : current.hash();
        nowTitle = current == null ? "" : current.title();
        nowArtist = current == null ? "" : current.artist();
        nowLength = current == null ? 0 : current.lengthTicks();
    }

    @Nullable
    private LibraryTrack currentLibraryTrack() {
        MusicLibrary.Snapshot library = MusicLibrary.current();
        if (announcementPlaying) {
            int index = announcement - announcements.size();
            return index >= 0 && index < library.announcements().size() ? library.announcements().get(index) : null;
        }
        if (libraryPlaylist == null)
            return null;
        List<LibraryTrack> tracks = library.playlists().getOrDefault(libraryPlaylist, List.of());
        return tracks.isEmpty() ? null : tracks.get(Math.floorMod(track, tracks.size()));
    }

    private int currentLength(Level level) {
        LibraryTrack libraryTrack = currentLibraryTrack();
        if (libraryTrack != null)
            return libraryTrack.lengthTicks();
        return songOf(current(), level).map(JukeboxSong::lengthInTicks).orElse(0);
    }

    private void resetForBoot() {
        session++;
    }

    private void rememberPlace(long now) {
        if (!started)

            return;
        if (announcementPlaying) {
            announcementPlaying = false;
            forcedInterruptedMusic = false;
            resumeTicks = 0;
            paused = false;
            return;
        }
        resumeTicks = paused ? pausedTicks : (int) Math.max(0, now - startTime);
    }

    private void pickUpPlace(Level level) {
        int length = currentLength(level);
        int at = resumeTicks;
        resumeTicks = 0;

        if (at <= 0 || length > 0 && at >= length - 40)
            return;
        if (paused)
            pausedTicks = at;
        else
            startTime = leadUntil - at;
    }

    private void startTrack(long now) {
        int count = serverTrackCount();
        if (count > 0)
            track = Math.floorMod(track, count);
        startTime = now + AudioProgram.START_LEAD_TICKS;
        leadUntil = startTime;
        pausedTicks = 0;
        session++;
        refreshNowPlaying();
    }

    private int serverTrackCount() {
        return libraryPlaylist == null ? currentPlaylist().size()
                : MusicLibrary.current().playlists().getOrDefault(libraryPlaylist, List.of()).size();
    }

    private int totalAnnouncements() {
        return announcements.size() + MusicLibrary.current().announcements().size();
    }

    private void advance(Level level, long now) {
        if (announcementPlaying) {
            announcementPlaying = false;
            if (forcedInterruptedMusic)
                track++;
            forcedInterruptedMusic = false;
        } else {
            track++;
            songsSinceAnnouncement++;
            if (frequency > 0 && totalAnnouncements() > 0 && songsSinceAnnouncement >= frequency) {
                songsSinceAnnouncement = 0;
                pickAnnouncement(level);
                announcementPlaying = true;
            }
        }
        startTrack(now);
    }

    private void pickAnnouncement(Level level) {
        int total = totalAnnouncements();
        if (total == 1) {
            announcement = 0;
        } else {
            int next;
            do {
                next = level.random.nextInt(total);
            } while (next == lastAnnouncement);
            announcement = next;
        }
        lastAnnouncement = announcement;
    }

    public void press(Button button, Level level) {
        long now = level.getGameTime();
        if (button == Button.POWER) {
            on = !on;
            return;
        }
        if (button == Button.LOAD_TARGET) {
            loadToAnnouncements = !loadToAnnouncements;
            return;
        }
        if (button == Button.ANNOUNCE_FREQUENCY) {
            frequency = (frequency + 1) % (MAX_FREQUENCY + 1);
            return;
        }
        if (!running || isBooting(now))
            return;
        switch (button) {
            case VOLUME_UP -> setVolume(volume() + 1);
            case VOLUME_DOWN -> setVolume(volume() - 1);
            default -> {
                if (!alarm)
                    pressTransport(button, level, now);
            }
        }
    }

    private void pressTransport(Button button, Level level, long now) {
        switch (button) {
            case NEXT, PREVIOUS -> {
                if (announcementPlaying) {
                    announcementPlaying = false;
                    forcedInterruptedMusic = false;
                } else {
                    track += button == Button.NEXT ? 1 : -1;
                }
                paused = false;
                startTrack(now);
            }
            case PAUSE -> {
                if (paused) {
                    paused = false;

                    leadUntil = now + AudioProgram.START_LEAD_TICKS;
                    startTime = leadUntil - pausedTicks;
                } else {
                    paused = true;
                    pausedTicks = (int) (now - startTime);
                }
                session++;
            }
            case ANNOUNCE -> {
                if (totalAnnouncements() == 0)
                    return;
                if (!announcementPlaying && !paused && hasCurrent())
                    forcedInterruptedMusic = true;
                pickAnnouncement(level);
                announcementPlaying = true;
                paused = false;
                startTrack(now);
            }
            case PLAYLIST_NEXT, PLAYLIST_PREVIOUS -> {
                selectPlaylist(button == Button.PLAYLIST_NEXT ? 1 : -1);
                track = 0;
                announcementPlaying = false;
                forcedInterruptedMusic = false;
                songsSinceAnnouncement = 0;
                paused = false;
                startTrack(now);
            }
            default -> {
            }
        }
    }

    private void selectPlaylist(int delta) {
        List<String> names = new ArrayList<>(MusicLibrary.current().playlists().keySet());
        int at = libraryPlaylist == null ? playlist : PLAYLISTS + Math.max(0, names.indexOf(libraryPlaylist));
        int next = Math.floorMod(at + delta, PLAYLISTS + names.size());
        if (next < PLAYLISTS) {
            libraryPlaylist = null;
            playlist = next;
        } else {
            libraryPlaylist = names.get(next - PLAYLISTS);
        }
        userPickedPlaylist = true;
    }

    private void setVolume(int value) {
        int clamped = Math.clamp(value, 0, MAX_VOLUME);
        if (announcementPlaying)
            announcementVolume = clamped;
        else
            musicVolume = clamped;
    }

    public boolean addDisc(ItemStack stack, Level level) {
        List<ItemStack> target = loadToAnnouncements ? announcements : currentPlaylist();
        int limit = loadToAnnouncements ? MAX_ANNOUNCEMENTS : TRACKS_PER_PLAYLIST;
        if (target.size() >= limit)
            return false;
        boolean switched = !loadToAnnouncements && libraryPlaylist != null;
        if (switched) {
            libraryPlaylist = null;
            userPickedPlaylist = true;
            track = currentPlaylist().size();
        }
        boolean wasEmpty = !hasCurrent();
        target.add(stack);
        if ((wasEmpty || switched) && running && started && !alarm)
            startTrack(level.getGameTime());
        return true;
    }

    public ItemStack ejectCurrent(Level level) {
        if (currentLibraryTrack() != null || current() == null)
            return ItemStack.EMPTY;
        List<ItemStack> list = announcementPlaying ? announcements : currentPlaylist();
        int index = announcementPlaying ? announcement : track;
        ItemStack removed = list.remove(Math.floorMod(index, list.size()));
        if (announcementPlaying) {
            announcementPlaying = false;
            forcedInterruptedMusic = false;
        }
        startTrack(level.getGameTime());
        return removed;
    }

    private List<ItemStack> currentPlaylist() {
        return playlists.get(playlist);
    }

    @Nullable
    public ItemStack current() {
        if (announcementPlaying)
            return announcement >= 0 && announcement < announcements.size() ? announcements.get(announcement) : null;
        if (libraryPlaylist != null)
            return null;
        List<ItemStack> list = currentPlaylist();
        return list.isEmpty() ? null : list.get(Math.floorMod(track, list.size()));
    }

    public boolean hasCurrent() {
        return current() != null || !nowHash.isEmpty();
    }

    public static Optional<JukeboxSong> songOf(@Nullable ItemStack stack, Level level) {
        if (stack == null || stack.isEmpty())
            return Optional.empty();
        JukeboxPlayable playable = stack.get(DataComponents.JUKEBOX_PLAYABLE);
        if (playable == null)
            return Optional.empty();
        return playable.song().unwrap(level.registryAccess()).map(Holder::value);
    }

    public AudioFeed feed(Level level) {
        long now = level.getGameTime();
        if (!running || isBooting(now) || alarm || paused || !started)
            return AudioFeed.EMPTY;
        float gain = volume() / (float) MAX_VOLUME;
        if (gain <= 0f)
            return AudioFeed.EMPTY;
        LibraryTrack libraryTrack = currentLibraryTrack();
        if (libraryTrack != null)
            return new AudioFeed(new AudioProgram(libraryTrack.soundId(), session, startTime), gain, Map.of());
        return songOf(current(), level)
                .map(s -> new AudioFeed(new AudioProgram(s.soundEvent().value().getLocation(), session, startTime), gain, Map.of()))
                .orElse(AudioFeed.EMPTY);
    }

    @Nullable
    private Level meterLevel;

    @Override
    public Meter meter() {
        if (meterLevel == null)
            return null;
        AudioFeed out = feed(meterLevel);
        if (out.music() == null)
            return null;
        AudioProgram program = out.music();
        return new Meter(program.sound(), program.session(), program.startTime(), out.musicGain(), out.musicGain());
    }

    @Override
    public boolean isAudioSource() {
        return true;
    }

    @Override
    public boolean isPlaybackSource() {
        return true;
    }

    @Override
    public AudioFeed sourceFeed(ServerRackBlockEntity rack, int depth) {
        return rack.getLevel() == null ? AudioFeed.EMPTY : feed(rack.getLevel());
    }

    public boolean isOn() {
        return on;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isBooting(long now) {
        return running && now - bootStart < BOOT_TICKS;
    }

    public long bootStart() {
        return bootStart;
    }

    public boolean isAlarm() {
        return alarm;
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isAnnouncementPlaying() {
        return announcementPlaying;
    }

    public boolean loadsToAnnouncements() {
        return loadToAnnouncements;
    }

    public int playlistIndex() {
        return playlist;
    }

    public String playlistName() {
        return libraryPlaylist != null ? libraryPlaylist : "Discs " + (playlist + 1);
    }

    public boolean isLibraryTrack() {
        return !nowHash.isEmpty();
    }

    public String nowTitle() {
        return nowTitle;
    }

    public String nowArtist() {
        return nowArtist;
    }

    public int nowLength() {
        return nowLength;
    }

    public int trackIndex() {
        int count = trackCount();
        return count == 0 ? 0 : Math.floorMod(track, count);
    }

    public int trackCount() {
        return libraryPlaylist != null ? libraryTrackCount : currentPlaylist().size();
    }

    public int announcementCount() {
        return announcements.size() + libraryAnnouncementCount;
    }

    public int frequency() {
        return frequency;
    }

    public int volume() {
        return announcementPlaying ? announcementVolume : musicVolume;
    }

    public int elapsedTicks(long now) {
        if (paused)
            return pausedTicks;
        if (!started)
            return 0;

        return (int) Math.max(0, Math.max(now, leadUntil) - startTime);
    }

    public void skipBoot(long now) {
        bootStart = now - BOOT_TICKS;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (List<ItemStack> list : playlists) {
            for (ItemStack stack : list)
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            list.clear();
        }
        for (ItemStack stack : announcements)
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        announcements.clear();
    }

    @Override
    protected String statusKey() {
        if (!running)
            return "gridaudio.module.status.deas.off";
        if (alarm)
            return "gridaudio.module.status.deas.disabled";
        return paused ? "gridaudio.module.status.deas.paused" : "gridaudio.module.status.deas.playing";
    }

    @Override
    protected int[] statusArgs() {
        return new int[]{playlist + 1, trackCount(), announcementCount(), session, track, volume(),
                announcementPlaying ? 1 : 0, paused ? 1 : 0, running ? 1 : 0, alarm ? 1 : 0, announcement,
                nowHash.hashCode(), playlistName().hashCode()};
    }

    private static ListTag saveDiscs(List<ItemStack> discs, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : discs)
            list.add(stack.save(registries));
        return list;
    }

    private static void loadDiscs(ListTag tag, List<ItemStack> into, HolderLookup.Provider registries) {
        into.clear();
        for (int i = 0; i < tag.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(registries, tag.getCompound(i));
            if (!stack.isEmpty())
                into.add(stack);
        }
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < PLAYLISTS; i++)
            tag.put("Playlist" + i, saveDiscs(playlists.get(i), registries));
        tag.put("Announcements", saveDiscs(announcements, registries));
        tag.putBoolean("On", on);
        tag.putBoolean("Running", running);
        tag.putBoolean("Alarm", alarm);
        tag.putBoolean("AlarmLatched", alarmLatched);
        tag.putBoolean("Paused", paused);
        tag.putBoolean("Started", started);
        tag.putBoolean("AnnPlaying", announcementPlaying);
        tag.putBoolean("Forced", forcedInterruptedMusic);
        tag.putBoolean("LoadAnn", loadToAnnouncements);
        tag.putBoolean("UserPicked", userPickedPlaylist);
        tag.putInt("PlaylistIndex", playlist);
        if (libraryPlaylist != null)
            tag.putString("LibraryPlaylist", libraryPlaylist);
        tag.putInt("Track", track);
        tag.putInt("AnnIndex", announcement);
        tag.putInt("LastAnn", lastAnnouncement);
        tag.putInt("SinceAnn", songsSinceAnnouncement);
        tag.putInt("Frequency", frequency);
        tag.putInt("MusicVolume", musicVolume);
        tag.putInt("AnnVolume", announcementVolume);
        tag.putInt("Session", session);
        tag.putLong("BootStart", bootStart);
        tag.putLong("StartTime", startTime);
        tag.putInt("PausedTicks", pausedTicks);
        tag.putInt("ResumeTicks", resumeTicks);
        tag.putInt("LibraryTracks", libraryTrackCount);
        tag.putInt("LibraryAnn", libraryAnnouncementCount);
        tag.putString("NowHash", nowHash);
        tag.putString("NowTitle", nowTitle);
        tag.putString("NowArtist", nowArtist);
        tag.putInt("NowLength", nowLength);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < PLAYLISTS; i++)
            loadDiscs(tag.getList("Playlist" + i, Tag.TAG_COMPOUND), playlists.get(i), registries);
        loadDiscs(tag.getList("Announcements", Tag.TAG_COMPOUND), announcements, registries);
        on = !tag.contains("On") || tag.getBoolean("On");
        running = tag.getBoolean("Running");
        alarm = tag.getBoolean("Alarm");
        alarmLatched = tag.getBoolean("AlarmLatched");
        paused = tag.getBoolean("Paused");
        started = tag.getBoolean("Started");
        announcementPlaying = tag.getBoolean("AnnPlaying");
        forcedInterruptedMusic = tag.getBoolean("Forced");
        loadToAnnouncements = tag.getBoolean("LoadAnn");
        userPickedPlaylist = tag.getBoolean("UserPicked");
        playlist = Math.clamp(tag.getInt("PlaylistIndex"), 0, PLAYLISTS - 1);
        libraryPlaylist = tag.contains("LibraryPlaylist") ? tag.getString("LibraryPlaylist") : null;
        track = tag.getInt("Track");
        announcement = tag.getInt("AnnIndex");
        lastAnnouncement = tag.contains("LastAnn") ? tag.getInt("LastAnn") : -1;
        songsSinceAnnouncement = tag.getInt("SinceAnn");
        frequency = tag.contains("Frequency") ? Math.clamp(tag.getInt("Frequency"), 0, MAX_FREQUENCY) : DEFAULT_FREQUENCY;
        musicVolume = tag.contains("MusicVolume") ? Math.clamp(tag.getInt("MusicVolume"), 0, MAX_VOLUME) : DEFAULT_MUSIC_VOLUME;
        announcementVolume = tag.contains("AnnVolume") ? Math.clamp(tag.getInt("AnnVolume"), 0, MAX_VOLUME) : DEFAULT_ANNOUNCEMENT_VOLUME;
        session = tag.getInt("Session");
        bootStart = tag.getLong("BootStart");
        startTime = tag.getLong("StartTime");
        pausedTicks = tag.getInt("PausedTicks");
        resumeTicks = tag.getInt("ResumeTicks");
        libraryTrackCount = tag.getInt("LibraryTracks");
        libraryAnnouncementCount = tag.getInt("LibraryAnn");
        nowHash = tag.getString("NowHash");
        nowTitle = tag.getString("NowTitle");
        nowArtist = tag.getString("NowArtist");
        nowLength = tag.getInt("NowLength");
    }
}
