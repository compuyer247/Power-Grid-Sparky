package au.pgsparky.audio.audio;

public enum StereoRole {
    MONO,
    LEFT,
    RIGHT;

    public static StereoRole byId(int id) {
        StereoRole[] values = values();
        return id >= 0 && id < values.length ? values[id] : MONO;
    }
}
