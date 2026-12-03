package au.pgsparky.audio.content;

public interface AudioSource {
    int MAX_PATCH_DEPTH = 4;

    int outputTerminal();

    AudioFeed feed(int depth);
}
