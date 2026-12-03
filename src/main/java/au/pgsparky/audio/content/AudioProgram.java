package au.pgsparky.audio.content;

import net.minecraft.resources.ResourceLocation;

public record AudioProgram(ResourceLocation sound, int session, long startTime) {
    public static final long NO_START_TIME = -1;

    public static final int START_LEAD_TICKS = 20;

    public AudioProgram(ResourceLocation sound, int session) {
        this(sound, session, NO_START_TIME);
    }
}
