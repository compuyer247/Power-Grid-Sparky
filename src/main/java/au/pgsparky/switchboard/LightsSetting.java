package au.pgsparky.switchboard;

public enum LightsSetting {
    OFF("off"),
    HALF("50"),
    FULL("100");

    private static final LightsSetting[] VALUES = values();

    public final String id;

    LightsSetting(String id) {
        this.id = id;
    }

    public boolean powers(int circuit) {
        return ordinal() > circuit;
    }

    public float knobAngle() {
        return -90f + 90f * ordinal();
    }

    public LightsSetting next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }

    public LightsSetting previous() {
        return VALUES[Math.max(0, ordinal() - 1)];
    }

    public static LightsSetting byIndex(int index) {
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, index))];
    }
}
