package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioProgram;
import au.pgsparky.audio.eas.EasAlert;
import au.pgsparky.audio.eas.EasEvent;
import au.pgsparky.audio.eas.EasMessage;
import au.pgsparky.audio.eas.WarningNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EasModule extends RackModule {
    private boolean powered;
    @Nullable private EasMessage current;

    private boolean fromStation;
    private int remaining;
    private int session;
    private int heardSerial;
    private boolean weatherOff;

    @Nullable private ServerLevel level;
    private BlockPos pos = BlockPos.ZERO;

    public EasModule() {
        super(ModuleType.EAS);
    }

    @Override
    public void tick(ServerRackBlockEntity rack, ServerLevel level, boolean nowPowered) {
        powered = nowPowered;
        this.level = level;
        this.pos = rack.getBlockPos();

        List<WarningNetwork.Warning> active = List.of();
        if (powered && !weatherOff) {
            WarningNetwork network = WarningNetwork.get(level);
            if (network.isOnline(level.getGameTime()))
                active = network.warningsAt(pos);
        }
        WarningNetwork.Warning newest = active.stream().max(Comparator.comparingInt(WarningNetwork.Warning::serial)).orElse(null);
        boolean stillInEffect = active.stream().anyMatch(w -> w.serial() == heardSerial);

        if (!powered) {
            clear();
        } else if (rack.isFireInput()) {
            if (kind() != EasAlert.FIRE)
                play(level, issueLocal(level, EasEvent.EVI), false);
        } else if (kind() == EasAlert.FIRE) {
            clear();
        } else if (newest != null && newest.serial() > heardSerial) {
            heardSerial = newest.serial();
            play(level, newest.message(), true);
        } else if (fromStation && !stillInEffect) {
            clear();
        } else if (current != null && --remaining <= 0) {
            clear();
        }
    }

    private EasMessage issueLocal(ServerLevel level, EasEvent event) {
        long time = level.getDayTime();
        return new EasMessage(event, localArea(level, pos), time / 24000, (int) (time % 24000));
    }

    private static String localArea(ServerLevel level, BlockPos pos) {
        WarningNetwork.Area area = WarningNetwork.get(level).areaAt(pos);
        if (area != null)
            return area.key();
        String path = level.getBiome(pos).unwrapKey().map(key -> key.location().getPath()).orElse("this_area");
        String clean = path.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return clean.isEmpty() ? "this_area" : clean.substring(0, Math.min(40, clean.length()));
    }

    private void play(ServerLevel level, EasMessage message, boolean station) {
        current = message;
        fromStation = station;
        remaining = message.estimatedTicks();
        session++;
    }

    private void clear() {
        if (current != null) {
            current = null;
            fromStation = false;
            remaining = 0;
            session++;
        }
    }

    @Nullable
    private EasAlert kind() {
        return current == null ? null : current.event().kind();
    }

    public Component pressButton() {
        EasAlert kind = kind();
        if (kind == EasAlert.FIRE)
            return Component.translatable("gridaudio.eas.fire_locked");
        if (kind != null) {
            clear();
            return Component.translatable("gridaudio.eas.acknowledged");
        }
        if (!powered || level == null)
            return Component.translatable("gridaudio.eas.no_power");
        play(level, issueLocal(level, EasEvent.RWT), false);
        return Component.translatable("gridaudio.eas.test_started");
    }

    public Component toggleWeather() {
        weatherOff = !weatherOff;
        if (weatherOff && fromStation)
            clear();
        return Component.translatable(weatherOff ? "gridaudio.eas.weather_off" : "gridaudio.eas.weather_on");
    }

    public boolean isWeatherOff() {
        return weatherOff;
    }

    @Nullable
    public EasAlert alert() {
        return kind();
    }

    @Nullable
    public EasMessage message() {
        return current;
    }

    public AudioFeed feed() {
        if (current == null)
            return AudioFeed.EMPTY;
        return new AudioFeed(new AudioProgram(current.sound(), session), 1f, Map.of(), true);
    }

    @Override
    public boolean isAudioSource() {
        return true;
    }

    @Override
    public AudioFeed sourceFeed(ServerRackBlockEntity rack, int depth) {
        return feed();
    }

    @Override
    protected String statusKey() {
        if (!powered)
            return "gridaudio.module.status.no_power";
        return current == null ? "gridaudio.module.status.eas.idle" : "gridaudio.module.status.eas." + current.event().kind().key();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (current != null) {
            tag.putString("Message", current.sound().toString());
            tag.putBoolean("FromStation", fromStation);
            tag.putInt("Remaining", remaining);
        }
        tag.putInt("HeardSerial", heardSerial);
        tag.putBoolean("WeatherOff", weatherOff);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        current = tag.contains("Message") ? EasMessage.parse(ResourceLocation.tryParse(tag.getString("Message"))) : null;
        fromStation = tag.getBoolean("FromStation");
        remaining = tag.getInt("Remaining");
        heardSerial = tag.getInt("HeardSerial");
        weatherOff = tag.getBoolean("WeatherOff");
    }
}
