package au.pgsparky.audio.client;

import com.sonicether.soundphysics.SoundPhysics;
import au.pgsparky.audio.GridAudio;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.concurrent.atomic.AtomicLong;

public final class SoundPhysicsBridge {
    private static final boolean PRESENT = ModList.get().isLoaded("sound_physics_remastered");
    private static final AtomicLong PROCESSED = new AtomicLong();
    private static volatile boolean disabled;

    public static boolean active() {
        return PRESENT && !disabled;
    }

    public static long processedCount() {
        return PROCESSED.get();
    }

    public static void process(int source, Vec3 pos, ResourceLocation sound) {
        if (!active())
            return;
        try {
            Spr.process(source, pos, sound);
            PROCESSED.incrementAndGet();
        } catch (Throwable error) {
            disabled = true;
            GridAudio.LOGGER.warn("Sound Physics Remastered integration turned off", error);
        }
    }

    private static final class Spr {
        public static void process(int source, Vec3 pos, ResourceLocation sound) {
            SoundPhysics.processSound(source, pos.x, pos.y, pos.z, SoundSource.BLOCKS, sound);
        }
    }

    private SoundPhysicsBridge() {}
}
