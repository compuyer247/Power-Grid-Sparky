package au.pgsparky.audio;

import au.pgsparky.PGSparky;
import au.pgsparky.audio.content.ModContent;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import org.slf4j.Logger;

public final class GridAudio {
    public static final String MOD_ID = PGSparky.MOD_ID;

    public static final String LEGACY_NAMESPACE = "gridaudio";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static void register(IEventBus modBus) {
        ModContent.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private GridAudio() {}
}
