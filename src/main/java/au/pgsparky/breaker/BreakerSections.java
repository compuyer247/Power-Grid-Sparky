package au.pgsparky.breaker;

public final class BreakerSections {
    private BreakerSections() {}

    public static final int COUNT = 3;
    public static final int V120 = 0, V240 = 1, V12 = 2;

    public static final String[] NAMES = {"120 V", "240 V", "12 V"};
    public static final float[] NOMINAL = {120f, 240f, 12f};

    public static final float RATIO_120 = 240f / 124f, RATIO_12 = 240f / 13.8f;

    public static final float WINDING_120 = 0.125f, WINDING_12 = 3.6f;
}
