package au.pgsparky.audio.voice;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.VolumeCategory;
import de.maxhenkel.voicechat.api.audiochannel.LocationalAudioChannel;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import au.pgsparky.audio.GridAudio;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@ForgeVoicechatPlugin
@EventBusSubscriber(modid = GridAudio.MOD_ID)
public final class PaVoicePlugin implements VoicechatPlugin {
    private static final String CATEGORY = "gridaudio_pa";
    private static final float MIN_RANGE = 6f;
    private static final long CHANNEL_IDLE_NANOS = TimeUnit.MILLISECONDS.toNanos(400);

    private record ChannelKey(UUID talker, ResourceKey<Level> dimension, BlockPos speaker) {}

    private static final class ActiveChannel {
        final LocationalAudioChannel channel;
        volatile long lastUsed;

        ActiveChannel(LocationalAudioChannel channel) {
            this.channel = channel;
        }
    }

    private static final Map<ChannelKey, ActiveChannel> CHANNELS = new ConcurrentHashMap<>();

    private static volatile VoicechatApi voicechatApi;

    @Override
    public String getPluginId() {
        return GridAudio.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        voicechatApi = api;
    }

    @Nullable
    public static VoicechatApi api() {
        return voicechatApi;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, this::onServerStarted);
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    private void onServerStarted(VoicechatServerStartedEvent event) {
        VoicechatServerApi api = event.getVoicechat();
        VolumeCategory category = api.volumeCategoryBuilder()
                .setId(CATEGORY)
                .setName("PA System")
                .setDescription("Voices coming through PA speakers")
                .setIcon(icon())
                .build();
        api.registerVolumeCategory(category);
        GridAudio.LOGGER.info("PA voice routing ready");
    }

    private static int[][] icon() {
        int[][] pixels = new int[16][16];
        for (int y = 3; y < 13; y++)
            for (int x = 3; x < 13; x++)
                pixels[y][x] = (x + y) % 2 == 0 ? 0xFF46484C : 0xFFCDCDC8;
        return pixels;
    }

    private void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null)
            return;
        byte[] opus = event.getPacket().getOpusEncodedData();
        if (opus == null || opus.length == 0)
            return;

        UUID talker = sender.getPlayer().getUuid();
        VoicechatServerApi api = event.getVoicechat();
        long now = System.nanoTime();
        for (PaVoiceRouter.Route route : PaVoiceRouter.routesFor(talker)) {
            float gain = route.voices().get(talker);
            for (PaVoiceRouter.Target target : route.targets()) {
                ChannelKey key = new ChannelKey(talker, route.level().dimension(), target.pos());
                ActiveChannel active = CHANNELS.get(key);
                if (active == null) {
                    LocationalAudioChannel created = api.createLocationalAudioChannel(UUID.randomUUID(),
                            api.fromServerLevel(route.level()),
                            api.createPosition(target.at().x, target.at().y, target.at().z));
                    if (created == null)
                        continue;
                    created.setCategory(CATEGORY);
                    active = new ActiveChannel(created);
                    CHANNELS.put(key, active);
                }

                active.channel.setDistance((float) Math.max(MIN_RANGE, target.range() * target.level() * gain));
                active.channel.setFilter(player -> !player.getUuid().equals(talker)
                        && target.listeners().contains(player.getUuid()));
                active.channel.send(opus);
                active.lastUsed = now;
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (CHANNELS.isEmpty())
            return;
        long now = System.nanoTime();
        CHANNELS.entrySet().removeIf(entry -> {
            if (now - entry.getValue().lastUsed < CHANNEL_IDLE_NANOS)
                return false;
            entry.getValue().channel.flush();
            return true;
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CHANNELS.clear();
        PaVoiceRouter.clearAll();
    }
}
