package au.pgsparky.audio.eas;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public enum EasAlert {
    FIRE("fire"),
    WEATHER("weather"),
    TEST("test");

    private final String key;

    EasAlert(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    @Nullable
    public static EasAlert fromSound(@Nullable ResourceLocation id) {
        EasMessage message = EasMessage.parse(id);
        return message == null ? null : message.event().kind();
    }
}
