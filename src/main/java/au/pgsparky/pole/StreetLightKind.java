package au.pgsparky.pole;

public enum StreetLightKind {
    LED("led", 60f),

    SODIUM("sodium", 100f);

    public final String name;
    public final float ratedPower;

    StreetLightKind(String name, float ratedPower) {
        this.name = name;
        this.ratedPower = ratedPower;
    }
}
