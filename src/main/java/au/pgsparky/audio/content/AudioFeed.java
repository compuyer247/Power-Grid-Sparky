package au.pgsparky.audio.content;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

public record AudioFeed(@Nullable AudioProgram music, float musicGain, Map<UUID, Float> voices, boolean emergency) {
    public static final AudioFeed EMPTY = new AudioFeed(null, 0f, Map.of(), false);

    public AudioFeed(@Nullable AudioProgram music, float musicGain, Map<UUID, Float> voices) {
        this(music, musicGain, voices, false);
    }
}
