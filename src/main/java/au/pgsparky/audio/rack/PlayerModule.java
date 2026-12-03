package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioProgram;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.Optional;

public class PlayerModule extends RackModule {
    private ItemStack disc = ItemStack.EMPTY;
    private int playTicks;
    private int session;
    private boolean powered;
    private boolean playing;

    private long startedAt;

    public PlayerModule() {
        super(ModuleType.AUDIO_PLAYER);
    }

    @Override
    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean nowPowered) {
        if (nowPowered != powered) {
            powered = nowPowered;
            if (powered) {
                playTicks = -AudioProgram.START_LEAD_TICKS;
                session++;
            }
        }
        Optional<JukeboxSong> song = song(level);
        playing = powered && song.isPresent();
        if (playing && ++playTicks >= song.get().lengthInTicks()) {
            playTicks = -AudioProgram.START_LEAD_TICKS;
            session++;
        }
        long start = level.getGameTime() - playTicks;
        if (playing && Math.abs(start - startedAt) > 2) {
            startedAt = start;
            rack.notifyUpdate();
        }
    }

    public Optional<JukeboxSong> currentSong(Level level) {
        return song(level);
    }

    public int elapsedSeconds(long gameTime) {
        return (int) Math.max(0, (gameTime - startedAt) / 20);
    }

    private Optional<JukeboxSong> song(Level level) {
        if (disc.isEmpty())
            return Optional.empty();
        JukeboxPlayable playable = disc.get(DataComponents.JUKEBOX_PLAYABLE);
        if (playable == null)
            return Optional.empty();
        return playable.song().unwrap(level.registryAccess()).map(Holder::value);
    }

    public AudioFeed feed(Level level) {
        if (!powered)
            return AudioFeed.EMPTY;
        return song(level)
                .map(s -> new AudioFeed(new AudioProgram(s.soundEvent().value().getLocation(), session, startedAt), 1f, Map.of()))
                .orElse(AudioFeed.EMPTY);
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

    public boolean insert(ItemStack stack) {
        if (!disc.isEmpty())
            return false;
        disc = stack;
        playTicks = -AudioProgram.START_LEAD_TICKS;
        session++;
        return true;
    }

    public ItemStack takeDisc() {
        ItemStack taken = disc;
        disc = ItemStack.EMPTY;
        session++;
        return taken;
    }

    public boolean hasDisc() {
        return !disc.isEmpty();
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        if (!disc.isEmpty())
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), takeDisc());
    }

    @Override
    protected String statusKey() {
        if (!powered)
            return "gridaudio.module.status.no_power";
        if (disc.isEmpty())
            return "gridaudio.module.status.player.empty";
        return playing ? "gridaudio.module.status.player.playing" : "gridaudio.module.status.player.ready";
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!disc.isEmpty())
            tag.put("Disc", disc.save(registries));
        tag.putInt("PlayTicks", playTicks);
        tag.putInt("Session", session);
        tag.putLong("StartedAt", startedAt);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        disc = tag.contains("Disc") ? ItemStack.parseOptional(registries, tag.getCompound("Disc")) : ItemStack.EMPTY;
        playTicks = tag.getInt("PlayTicks");
        session = tag.getInt("Session");
        startedAt = tag.getLong("StartedAt");
    }
}
