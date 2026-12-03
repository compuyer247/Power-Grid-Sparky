package au.pgsparky.audio.client.engine;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.client.EasSounds;
import au.pgsparky.audio.client.LibraryClient;
import au.pgsparky.audio.client.SoundPhysicsBridge;
import au.pgsparky.audio.eas.EasMessage;
import au.pgsparky.audio.library.LibraryTrack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public final class GridAudioEngine {
    public record Scene(List<EmitterSpec> emitters, List<MeterTap> meters, boolean paused) {
        public Scene(List<EmitterSpec> emitters, boolean paused) {
            this(emitters, List.of(), paused);
        }
    }

    public record MeterTap(PlayerKey key, double songSeconds, long atNanos) {}

    private static final Map<PlayerKey, float[]> LEVELS = new java.util.concurrent.ConcurrentHashMap<>();

    public static float[] level(PlayerKey key) {
        return LEVELS.get(key);
    }

    private static final long ACTIVE_SLEEP_MILLIS = 5;
    private static final long IDLE_SLEEP_MILLIS = 25;
    private static final long PLAYER_LINGER_NANOS = 1_000_000_000L;
    private static final long ACOUSTIC_UPDATE_NANOS = 500_000_000L;

    private static final AtomicReference<Scene> SCENE = new AtomicReference<>(new Scene(List.of(), false));
    private static volatile int generation;
    private static Thread thread;

    static volatile float lastConeInner = 360f;

    static volatile double lastStartSeconds = Double.NaN;

    public static double lastStartSeconds() {
        return lastStartSeconds;
    }
    private static volatile int emitterCount;
    private static volatile int libraryEmitterCount;
    private static volatile double spreadMillis = Double.NaN;
    private static volatile double clockErrorMillis = Double.NaN;
    private static volatile long jumps;

    private static final Map<BlockPos, AudioEmitter> EMITTERS = new HashMap<>();
    private static final Map<PlayerKey, AudioPlayer> PLAYERS = new HashMap<>();
    private static final Map<BlockPos, Long> NEXT_ACOUSTICS = new HashMap<>();
    private static int seenGeneration;
    private static boolean loggedError;

    public static synchronized void submit(Scene scene) {
        SCENE.set(scene);
        if (thread == null && (!scene.emitters().isEmpty() || !scene.meters().isEmpty())) {
            thread = new Thread(GridAudioEngine::run, "Grid Audio engine");
            thread.setDaemon(true);
            thread.start();
        }
    }

    public static void onSoundEngineReloaded() {
        generation++;
    }

    private static void run() {
        while (true) {
            boolean busy = false;
            try {
                busy = tick();
            } catch (Throwable error) {
                if (!loggedError) {
                    loggedError = true;
                    GridAudio.LOGGER.error("Grid Audio engine error", error);
                }
            }
            try {
                Thread.sleep(busy ? ACTIVE_SLEEP_MILLIS : IDLE_SLEEP_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static boolean tick() {
        if (ALC10.alcGetCurrentContext() == 0L)
            return false;
        if (seenGeneration != generation) {
            seenGeneration = generation;
            EMITTERS.clear();
            PLAYERS.values().forEach(AudioPlayer::close);
            PLAYERS.clear();
            LEVELS.clear();
        }
        Scene scene = SCENE.get();
        long now = System.nanoTime();
        Map<BlockPos, EmitterSpec> wanted = new HashMap<>();
        for (EmitterSpec spec : scene.emitters())
            wanted.put(spec.pos(), spec);

        for (Iterator<Map.Entry<BlockPos, AudioEmitter>> it = EMITTERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, AudioEmitter> entry = it.next();
            EmitterSpec spec = wanted.get(entry.getKey());
            if (spec == null || !spec.sameWire(entry.getValue().spec)) {
                entry.getValue().delete();
                NEXT_ACOUSTICS.remove(entry.getKey());
                it.remove();
            }
        }

        for (EmitterSpec spec : wanted.values()) {
            AudioPlayer player = PLAYERS.get(spec.key());
            if (player == null) {
                player = new AudioPlayer(spec.key(), opener(spec.key()), spec.songSeconds(), spec.atNanos());
                PLAYERS.put(spec.key(), player);
            } else if (player.reanchor(spec.songSeconds(), spec.atNanos())) {
                jumps++;
            }
            AudioEmitter emitter = EMITTERS.get(spec.pos());
            if (emitter == null)
                EMITTERS.put(spec.pos(), new AudioEmitter(spec, player));
            else
                emitter.spec = spec;
        }

        java.util.Set<PlayerKey> metered = new java.util.HashSet<>();
        for (MeterTap tap : scene.meters()) {
            metered.add(tap.key());
            AudioPlayer player = PLAYERS.get(tap.key());
            if (player == null)
                PLAYERS.put(tap.key(), new AudioPlayer(tap.key(), opener(tap.key()), tap.songSeconds(), tap.atNanos()));
            else if (player.reanchor(tap.songSeconds(), tap.atNanos()))
                jumps++;
        }

        for (Iterator<AudioPlayer> it = PLAYERS.values().iterator(); it.hasNext(); ) {
            AudioPlayer player = it.next();
            boolean used = metered.contains(player.key) || EMITTERS.values().stream().anyMatch(e -> e.player == player);
            if (used) {
                player.unusedSince = -1;
            } else if (player.unusedSince < 0) {
                player.unusedSince = now;
            } else if (now - player.unusedSince > PLAYER_LINGER_NANOS) {
                player.close();
                LEVELS.remove(player.key);
                it.remove();
                continue;
            }
            player.setPaused(scene.paused(), now);
            player.update(now);
            player.measure(now);
            LEVELS.put(player.key, new float[]{player.levelA(), player.levelB()});
        }

        for (Map.Entry<BlockPos, AudioEmitter> entry : EMITTERS.entrySet()) {
            AudioEmitter emitter = entry.getValue();
            emitter.update(now, scene.paused());
            long due = NEXT_ACOUSTICS.computeIfAbsent(entry.getKey(), k -> now + (Math.floorMod(k.hashCode(), 10) * ACOUSTIC_UPDATE_NANOS / 10));
            if (emitter.isPlaying() && now >= due) {
                NEXT_ACOUSTICS.put(entry.getKey(), now + ACOUSTIC_UPDATE_NANOS);
                acoustics(emitter);
            }
        }
        measure(now);
        return !EMITTERS.isEmpty() || !PLAYERS.isEmpty();
    }

    private static void acoustics(AudioEmitter emitter) {
        if (!SoundPhysicsBridge.active())
            return;
        int source = emitter.source();
        Vec3 pos = emitter.spec.position();
        var id = emitter.spec.key().sound();
        int expected = generation;
        Minecraft.getInstance().getSoundManager().soundEngine.executor.execute(() -> {
            if (expected != generation || emitter.isDeleted())
                return;

            AL10.alSource3f(source, AL10.AL_POSITION, (float) pos.x, (float) pos.y, (float) pos.z);
            AL10.alGetError();
            SoundPhysicsBridge.process(source, pos, id);
        });
    }

    private static void measure(long now) {
        int count = 0, library = 0;
        double spread = Double.NaN, worst = Double.NaN;
        Map<AudioPlayer, List<AudioEmitter>> byPlayer = new HashMap<>();
        for (AudioEmitter emitter : EMITTERS.values()) {
            count++;
            if (emitter.spec.library() && emitter.isPlaying())
                library++;
            if (emitter.isPlaying() && !Double.isNaN(emitter.position()))
                byPlayer.computeIfAbsent(emitter.player, p -> new ArrayList<>()).add(emitter);
        }
        for (Map.Entry<AudioPlayer, List<AudioEmitter>> entry : byPlayer.entrySet()) {
            AudioPlayer player = entry.getKey();
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            double clock = player.clockFrame(now);
            for (AudioEmitter e : entry.getValue()) {
                min = Math.min(min, e.position());
                max = Math.max(max, e.position());
                double error = Math.abs(e.position() - clock) * 1000.0 / player.rate();
                worst = Double.isNaN(worst) ? error : Math.max(worst, error);
            }
            if (entry.getValue().size() > 1) {
                double ms = (max - min) * 1000.0 / player.rate();
                spread = Double.isNaN(spread) ? ms : Math.max(spread, ms);
            }
        }
        float nudge = 0f;
        for (AudioEmitter e : EMITTERS.values())
            if (e.isPlaying())
                nudge = Math.max(nudge, Math.abs(1f - e.pitch));
        speedCorrection = nudge;
        emitterCount = count;
        libraryEmitterCount = library;
        spreadMillis = spread;
        clockErrorMillis = worst;
    }

    private static Supplier<CompletableFuture<AudioStream>> opener(PlayerKey key) {
        String hash = LibraryTrack.hashOf(key.sound());
        if (hash != null)
            return () -> CompletableFuture.supplyAsync(() -> LibraryClient.open(hash), Util.backgroundExecutor());
        EasMessage alert = EasMessage.parse(key.sound());
        if (alert != null)
            return () -> EasSounds.stream(alert);
        return () -> {
            SoundManager manager = Minecraft.getInstance().getSoundManager();
            WeighedSoundEvents events = manager.getSoundEvent(key.sound());
            Sound sound = events == null ? null : events.getSound(RandomSource.create());
            if (sound == null || sound == SoundManager.EMPTY_SOUND)
                return CompletableFuture.failedFuture(new IllegalArgumentException("Unknown sound " + key.sound()));
            return manager.soundEngine.soundBuffers.getStream(sound.getPath(), false);
        };
    }

    public static int emitterCount() {
        return emitterCount;
    }

    public static int libraryEmitterCount() {
        return libraryEmitterCount;
    }

    public static double spreadMillis() {
        return spreadMillis;
    }

    public static double clockErrorMillis() {
        return clockErrorMillis;
    }

    public static float lastConeInner() {
        return lastConeInner;
    }

    public static float speedCorrection() {
        return speedCorrection;
    }

    private static volatile float speedCorrection;

    public static long jumps() {
        return jumps;
    }

    private GridAudioEngine() {}
}
