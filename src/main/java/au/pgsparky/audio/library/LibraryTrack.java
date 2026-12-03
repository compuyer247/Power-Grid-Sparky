package au.pgsparky.audio.library;

import au.pgsparky.audio.GridAudio;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record LibraryTrack(String hash, String extension, long size, String title, String artist, int lengthTicks) {
    private static final String PREFIX = "library/";

    public ResourceLocation soundId() {
        return GridAudio.id(PREFIX + hash);
    }

    @Nullable
    public static String hashOf(@Nullable ResourceLocation id) {
        if (id == null || !id.getNamespace().equals(GridAudio.MOD_ID) || !id.getPath().startsWith(PREFIX))
            return null;
        String hash = id.getPath().substring(PREFIX.length());
        return isValidHash(hash) ? hash : null;
    }

    public static boolean isValidHash(String hash) {
        return hash != null && hash.matches("[0-9a-f]{64}");
    }

    public static boolean isValidExtension(String extension) {
        return "ogg".equals(extension) || "wav".equals(extension) || "mp3".equals(extension);
    }
}
