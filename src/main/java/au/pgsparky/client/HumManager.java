package au.pgsparky.client;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.sound.IHummingFixture;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;

public final class HumManager {
    private HumManager() {}

    private static final Map<BlockEntity, HumSoundInstance> PLAYING = new IdentityHashMap<>();
    private static int tickCounter;

    public static void onClientTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            stopAll();
            return;
        }

        PLAYING.values().removeIf(HumSoundInstance::isStopped);

        if (++tickCounter % 5 != 0)
            return;

        var cfg = SparkyConfig.CLIENT;
        int max = SparkyConfig.get(cfg.humMaxSources);
        double range = SparkyConfig.get(cfg.humRange);
        double rangeSq = range * range;
        boolean enabled = max > 0 && SparkyConfig.get(cfg.humVolume) > 0;

        var camera = mc.gameRenderer.getMainCamera().getPosition();
        var candidates = new ArrayList<BlockEntity>();
        if (enabled) {
            for (var be : HumTracker.lit()) {
                if (be.isRemoved() || be.getLevel() != mc.level || !(be instanceof IHummingFixture fixture) || !fixture.isHumming())
                    continue;
                if (be.getBlockPos().getCenter().distanceToSqr(camera) <= rangeSq)
                    candidates.add(be);
            }
            candidates.sort(Comparator.comparingDouble(be -> be.getBlockPos().getCenter().distanceToSqr(camera)));
        }
        var chosen = new HashSet<BlockEntity>(candidates.subList(0, Math.min(max, candidates.size())));

        var it = PLAYING.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!chosen.contains(entry.getKey())) {
                entry.getValue().fadeOut();
                it.remove();
            }
        }

        var sounds = mc.getSoundManager();
        for (var be : chosen) {
            if (PLAYING.containsKey(be))
                continue;
            var instance = create(be);
            if (instance == null)
                continue;
            PLAYING.put(be, instance);
            sounds.play(instance);
        }
    }

    private static HumSoundInstance create(BlockEntity be) {
        return be instanceof IHummingFixture ? new HumSoundInstance(cast(be)) : null;
    }

    @SuppressWarnings("unchecked")
    private static <B extends BlockEntity & IHummingFixture> B cast(BlockEntity be) {
        return (B) be;
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        stopAll();
        HumTracker.clear();
    }

    public static void stopAll() {
        if (PLAYING.isEmpty())
            return;
        PLAYING.values().forEach(HumSoundInstance::fadeOut);
        PLAYING.clear();
    }
}
