package au.pgsparky.breaker;

public final class BreakerTrip {
    private BreakerTrip() {}

    public static final float INSTANT_MULTIPLE = 8f;
    public static final float THERMAL_START = 1.13f;
    public static final float TRIP_HEAT = 600f;
    public static final float COOLING = 2f;

    public static boolean isShort(float amps, int rating) {
        return rating > 0 && amps / rating > INSTANT_MULTIPLE;
    }

    public static float step(float heat, float amps, int rating) {
        if (rating <= 0)
            return 0;
        if (isShort(amps, rating))
            return heat;
        float ratio = amps / rating;
        if (ratio > THERMAL_START)
            return heat + ratio * ratio - 1f;
        return cool(heat);
    }

    public static float cool(float heat) {
        return Math.max(0, heat - COOLING);
    }

    public static boolean trips(float heat) {
        return heat >= TRIP_HEAT;
    }
}
