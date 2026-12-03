package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioFeed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public abstract class RackModule {
    private final ModuleType type;
    private String syncedKey = "";
    private int[] syncedArgs = new int[0];

    protected RackModule(ModuleType type) {
        this.type = type;
    }

    public ModuleType type() {
        return type;
    }

    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean powered) {
    }

    private boolean powered;

    public boolean isPowered() {
        return powered;
    }

    void setPowered(boolean value) {
        powered = value;
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
    }

    public boolean isAudioSource() {
        return false;
    }

    public boolean isPlaybackSource() {
        return false;
    }

    public AudioFeed sourceFeed(ServerRackBlockEntity rack, int depth) {
        return AudioFeed.EMPTY;
    }

    public void dropContents(Level level, BlockPos pos) {
    }

    protected abstract String statusKey();

    protected int[] statusArgs() {
        return new int[0];
    }

    public record Meter(ResourceLocation sound, int session, long start, float gainA, float gainB) {
        int hash() {
            return java.util.Objects.hash(sound, session, start, Math.round(gainA * 50), Math.round(gainB * 50));
        }
    }

    @Nullable
    public Meter meter() {
        return null;
    }

    @Nullable
    private Meter syncedMeter;

    final void writeStatus(CompoundTag tag) {
        tag.putString("StatusKey", statusKey());
        tag.putIntArray("StatusArgs", statusArgs().clone());
        Meter meter = meter();
        if (meter != null) {
            CompoundTag m = new CompoundTag();
            m.putString("Sound", meter.sound().toString());
            m.putInt("Session", meter.session());
            m.putLong("Start", meter.start());
            m.putFloat("GainA", meter.gainA());
            m.putFloat("GainB", meter.gainB());
            tag.put("Meter", m);
        }
    }

    final void readStatus(CompoundTag tag) {
        syncedKey = tag.getString("StatusKey");
        syncedArgs = tag.getIntArray("StatusArgs").clone();
        syncedMeter = null;
        if (tag.contains("Meter")) {
            CompoundTag m = tag.getCompound("Meter");
            ResourceLocation sound = ResourceLocation.tryParse(m.getString("Sound"));
            if (sound != null)
                syncedMeter = new Meter(sound, m.getInt("Session"), m.getLong("Start"), m.getFloat("GainA"), m.getFloat("GainB"));
        }
    }

    final int statusHash() {
        Meter meter = meter();
        return 31 * (31 * statusKey().hashCode() + java.util.Arrays.hashCode(statusArgs())) + (meter == null ? 0 : meter.hash());
    }

    @Nullable
    public Meter syncedMeter() {
        return syncedMeter;
    }

    public String syncedStatusKey() {
        return syncedKey;
    }

    public Component statusText() {
        if (syncedKey.isEmpty())
            return Component.empty();
        Object[] args = new Object[syncedArgs.length];
        for (int i = 0; i < args.length; i++)
            args[i] = syncedArgs[i];
        return Component.translatable(syncedKey, args);
    }
}
