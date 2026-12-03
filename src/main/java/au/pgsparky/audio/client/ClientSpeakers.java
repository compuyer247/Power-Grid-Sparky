package au.pgsparky.audio.client;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.client.engine.EmitterSpec;
import au.pgsparky.audio.client.engine.GridAudioEngine;
import au.pgsparky.audio.client.engine.PlayerKey;
import au.pgsparky.audio.content.AudioProgram;
import au.pgsparky.audio.content.SpeakerBlockEntity;
import au.pgsparky.audio.rack.RackModule;
import au.pgsparky.audio.rack.ServerRackBlockEntity;
import au.pgsparky.audio.eas.EasAlert;
import au.pgsparky.audio.library.LibraryTrack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = GridAudio.MOD_ID, value = Dist.CLIENT)
public final class ClientSpeakers {
    private static final int MAX_VOICES = 16;
    private static final int MAX_SUB_VOICES = 4;

    private static final Set<SpeakerBlockEntity> TRACKED = new HashSet<>();

    public static void track(SpeakerBlockEntity speaker) {
        TRACKED.add(speaker);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            TRACKED.clear();
            RACKS.clear();
            GridAudioEngine.submit(new GridAudioEngine.Scene(List.of(), false));
            return;
        }

        Vec3 ear = listener();
        TRACKED.removeIf(s -> s.isRemoved() || s.getLevel() != mc.level);
        List<SpeakerBlockEntity> nearest = TRACKED.stream()
                .filter(s -> s.sound() != null && s.signal() > 0)
                .filter(s -> s.soundPosition().distanceToSqr(ear) < s.listenRange() * s.listenRange())
                .filter(s -> canPlay(s.sound()))
                .sorted(Comparator.comparingDouble(s -> s.soundPosition().distanceToSqr(ear)))
                .toList();

        long now = System.nanoTime();

        double ticks = mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false);
        float music = mc.options.getSoundSourceVolume(SoundSource.RECORDS);
        List<EmitterSpec> specs = new ArrayList<>();
        for (SpeakerBlockEntity speaker : selectVoices(nearest)) {
            ResourceLocation sound = speaker.sound();
            boolean alert = EasAlert.fromSound(sound) != null;
            long start = speaker.programStart();

            double songSeconds = start == AudioProgram.NO_START_TIME ? Double.NaN : (ticks - start) / 20.0;

            float slider = alert ? 1f : music;
            Vec3 at = speaker.soundPosition();

            float signal = speaker.signal();
            float drive = Math.max(1f, signal);
            float gain = Math.min(1f, signal) * speaker.acoustics().gainAt(at.distanceTo(ear)) * slider;
            specs.add(new EmitterSpec(speaker.getBlockPos().immutable(), new PlayerKey(sound, speaker.session(), start),
                    speaker.stereoRole(), speaker.acoustics(), at, speaker.soundDirection(),
                    gain, drive, speaker.ampClip(), songSeconds, now, LibraryTrack.hashOf(sound) != null));
        }
        GridAudioEngine.submit(new GridAudioEngine.Scene(specs, meterTaps(mc, ear, ticks, now), mc.isPaused()));
    }

    private static final double METER_RANGE = 24;
    private static final Set<ServerRackBlockEntity> RACKS = new HashSet<>();

    public static void trackRack(ServerRackBlockEntity rack) {
        RACKS.add(rack);
    }

    private static List<GridAudioEngine.MeterTap> meterTaps(Minecraft mc, Vec3 ear, double ticks, long now) {
        RACKS.removeIf(r -> r.isRemoved() || r.getLevel() != mc.level);
        Set<PlayerKey> seen = new HashSet<>();
        List<GridAudioEngine.MeterTap> taps = new ArrayList<>();
        for (ServerRackBlockEntity rack : RACKS) {
            if (rack.getBlockPos().getCenter().distanceToSqr(ear) > METER_RANGE * METER_RANGE)
                continue;
            for (int slot = 0; slot < ServerRackBlockEntity.SLOTS; slot++) {
                RackModule module = rack.module(slot);
                RackModule.Meter meter = module == null ? null : module.syncedMeter();
                if (meter == null || !canPlay(meter.sound()))
                    continue;
                PlayerKey key = new PlayerKey(meter.sound(), meter.session(), meter.start());
                if (seen.add(key))
                    taps.add(new GridAudioEngine.MeterTap(key,
                            meter.start() == AudioProgram.NO_START_TIME ? Double.NaN : (ticks - meter.start()) / 20.0, now));
            }
        }
        return taps;
    }

    private static Vec3 listener() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameRenderer.getMainCamera().isInitialized()
                ? mc.gameRenderer.getMainCamera().getPosition()
                : mc.player.getEyePosition();
    }

    private static boolean canPlay(ResourceLocation sound) {
        String hash = LibraryTrack.hashOf(sound);
        return hash == null || LibraryClient.ensure(hash);
    }

    public static int trackedCount() {
        return TRACKED.size();
    }

    public static long activeLibraryVoices() {
        return GridAudioEngine.libraryEmitterCount();
    }

    private static List<SpeakerBlockEntity> selectVoices(List<SpeakerBlockEntity> nearest) {
        List<SpeakerBlockEntity> voices = new ArrayList<>(
                nearest.stream().filter(SpeakerBlockEntity::isSubwoofer).limit(MAX_SUB_VOICES).toList());
        nearest.stream().filter(s -> !s.isSubwoofer()).limit(MAX_VOICES - voices.size()).forEach(voices::add);
        return voices;
    }

    @EventBusSubscriber(modid = GridAudio.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reload {
        @SubscribeEvent
        public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
            GridAudioEngine.onSoundEngineReloaded();
        }

        private Reload() {}
    }

    private ClientSpeakers() {}
}
