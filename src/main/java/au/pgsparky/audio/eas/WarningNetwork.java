package au.pgsparky.audio.eas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class WarningNetwork extends SavedData {
    private static final String NAME = "pgsparky_eas_network";
    public static final int MIN_RADIUS = 16;
    public static final int MAX_RADIUS = 1024;
    public static final int MAX_AREAS = 32;
    public static final int MAX_NAME = 24;

    private static final int ONLINE_TICKS = 40;
    private static final int FLOOD_RAIN_TICKS = 20 * 60 * 5;
    private static final float TORNADO_CHANCE = 0.25f;

    private static final int BROADCAST_MARGIN_TICKS = 200;

    public record Area(int id, String name, int x, int z, int radius) {
        public boolean contains(BlockPos pos) {
            long dx = pos.getX() - x, dz = pos.getZ() - z;
            return dx * dx + dz * dz <= (long) radius * radius;
        }

        public String key() {
            return keyOf(name);
        }
    }

    public record Warning(EasMessage message, long expiresAt, int serial) {}

    private static final class AreaWeather {
        boolean storm, snow, flood;
    }

    private final List<Area> areas = new ArrayList<>();
    private final Map<Integer, Warning> warnings = new HashMap<>();
    private final Map<Integer, AreaWeather> weather = new HashMap<>();
    private int nextId = 1;
    private int nextSerial = 1;
    private int revision;
    private boolean autoWeather = true;
    private int rainTicks;
    private long onlineUntil = Long.MIN_VALUE;
    private long lastWeatherTick = Long.MIN_VALUE;

    public static WarningNetwork get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WarningNetwork::new, WarningNetwork::load, null), NAME);
    }

    public static String cleanName(String name) {
        String clean = name.replaceAll("[^A-Za-z0-9 '\\-]", "").replaceAll("\\s+", " ").trim();
        return clean.substring(0, Math.min(MAX_NAME, clean.length())).trim();
    }

    static String keyOf(String name) {
        String key = name.toLowerCase(Locale.ROOT).replace("'", "").replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return key.isEmpty() ? "this_area" : key;
    }

    public void stationTick(ServerLevel level) {
        long now = level.getGameTime();
        onlineUntil = now + ONLINE_TICKS;
        if (lastWeatherTick == now)
            return;
        lastWeatherTick = now;
        if (warnings.values().removeIf(w -> now >= w.expiresAt()))
            changed();
        if (autoWeather)
            watchWeather(level);
    }

    public boolean isOnline(long now) {
        return now <= onlineUntil;
    }

    private void watchWeather(ServerLevel level) {
        boolean thunder = level.isThundering();
        boolean rain = level.isRaining();
        rainTicks = rain ? rainTicks + 1 : 0;
        for (Area area : areas) {
            AreaWeather state = weather.computeIfAbsent(area.id(), id -> new AreaWeather());
            boolean snow = rain && snowsAt(level, area);
            if (!thunder)
                state.storm = false;
            if (!rain) {
                state.snow = false;
                state.flood = false;
            }
            EasEvent event = null;
            if (thunder && !state.storm) {
                state.storm = true;
                event = snow ? EasEvent.WSW : level.random.nextFloat() < TORNADO_CHANCE ? EasEvent.TOR : EasEvent.SVR;
            } else if (snow && !state.snow) {
                state.snow = true;
                event = EasEvent.WSW;
            } else if (rain && !snow && rainTicks > FLOOD_RAIN_TICKS && !state.flood) {
                state.flood = true;
                event = EasEvent.FFW;
            }
            if (event != null)
                issue(level, area.id(), event);
        }
    }

    private static boolean snowsAt(ServerLevel level, Area area) {
        var source = level.getChunkSource();
        var biome = source.getGenerator().getBiomeSource().getNoiseBiome(area.x() >> 2, 64 >> 2, area.z() >> 2, source.randomState().sampler());
        return biome.value().getPrecipitationAt(new BlockPos(area.x(), 64, area.z())) == Biome.Precipitation.SNOW;
    }

    @Nullable
    public Warning issue(ServerLevel level, int areaId, EasEvent event) {
        Area area = area(areaId);
        if (area == null || event.kind() == EasAlert.FIRE)
            return null;
        long time = level.getDayTime();
        EasMessage message = new EasMessage(event, area.key(), time / 24000, (int) (time % 24000));
        long inEffect = Math.max(event.minutes() * 1000L / 60, message.estimatedTicks() + BROADCAST_MARGIN_TICKS);
        Warning warning = new Warning(message, level.getGameTime() + inEffect, nextSerial++);
        warnings.put(areaId, warning);
        changed();
        return warning;
    }

    public boolean cancel(int areaId) {
        boolean removed = warnings.remove(areaId) != null;
        if (removed)
            changed();
        return removed;
    }

    @Nullable
    public Area addArea(String name, int x, int z, int radius) {
        String clean = cleanName(name);
        if (clean.isEmpty() || areas.size() >= MAX_AREAS)
            return null;
        Area area = new Area(nextId++, clean, x, z, Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radius)));
        areas.add(area);
        changed();
        return area;
    }

    public boolean removeArea(int areaId) {
        boolean removed = areas.removeIf(a -> a.id() == areaId);
        if (removed) {
            warnings.remove(areaId);
            weather.remove(areaId);
            changed();
        }
        return removed;
    }

    public void setAutoWeather(boolean on) {
        if (autoWeather != on) {
            autoWeather = on;
            changed();
        }
    }

    public boolean autoWeather() {
        return autoWeather;
    }

    @Nullable
    public Area areaAt(BlockPos pos) {
        return areas.stream().filter(a -> a.contains(pos)).min(Comparator.comparingInt(Area::radius)).orElse(null);
    }

    public List<Warning> warningsAt(BlockPos pos) {
        List<Warning> found = new ArrayList<>();
        for (Area area : areas) {
            Warning warning = warnings.get(area.id());
            if (warning != null && area.contains(pos))
                found.add(warning);
        }
        return found;
    }

    @Nullable
    public Area area(int id) {
        for (Area area : areas)
            if (area.id() == id)
                return area;
        return null;
    }

    @Nullable
    public Warning warning(int areaId) {
        return warnings.get(areaId);
    }

    public List<Area> areas() {
        return List.copyOf(areas);
    }

    public int warningCount() {
        return warnings.size();
    }

    public int revision() {
        return revision;
    }

    private void changed() {
        revision++;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Area area : areas) {
            CompoundTag a = new CompoundTag();
            a.putInt("Id", area.id());
            a.putString("Name", area.name());
            a.putInt("X", area.x());
            a.putInt("Z", area.z());
            a.putInt("Radius", area.radius());
            AreaWeather state = weather.get(area.id());
            if (state != null) {
                a.putBoolean("Storm", state.storm);
                a.putBoolean("Snow", state.snow);
                a.putBoolean("Flood", state.flood);
            }
            Warning warning = warnings.get(area.id());
            if (warning != null) {
                a.putString("Warning", warning.message().sound().toString());
                a.putLong("Expires", warning.expiresAt());
                a.putInt("Serial", warning.serial());
            }
            list.add(a);
        }
        tag.put("Areas", list);
        tag.putInt("NextId", nextId);
        tag.putInt("NextSerial", nextSerial);
        tag.putBoolean("AutoWeather", autoWeather);
        tag.putInt("RainTicks", rainTicks);
        return tag;
    }

    private static WarningNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        WarningNetwork network = new WarningNetwork();
        for (Tag t : tag.getList("Areas", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            Area area = new Area(a.getInt("Id"), cleanName(a.getString("Name")), a.getInt("X"), a.getInt("Z"),
                    Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, a.getInt("Radius"))));
            if (area.name().isEmpty())
                continue;
            network.areas.add(area);
            AreaWeather state = new AreaWeather();
            state.storm = a.getBoolean("Storm");
            state.snow = a.getBoolean("Snow");
            state.flood = a.getBoolean("Flood");
            network.weather.put(area.id(), state);
            EasMessage message = a.contains("Warning") ? EasMessage.parse(ResourceLocation.tryParse(a.getString("Warning"))) : null;
            if (message != null)
                network.warnings.put(area.id(), new Warning(message, a.getLong("Expires"), a.getInt("Serial")));
        }
        network.nextId = Math.max(1, tag.getInt("NextId"));
        network.nextSerial = Math.max(1, tag.getInt("NextSerial"));
        network.autoWeather = !tag.contains("AutoWeather") || tag.getBoolean("AutoWeather");
        network.rainTicks = tag.getInt("RainTicks");
        return network;
    }
}
