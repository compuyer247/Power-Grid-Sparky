package au.pgsparky.block;

import java.util.Arrays;

public final class FixtureVisuals {
    public final LampState[] lastLamp;

    public final float[] litAt;

    public final float[] unlitAt;

    public final float[] preheatAt;

    public final int[] seed;

    public FixtureVisuals(long positionSeed, int tubes) {
        lastLamp = new LampState[tubes];
        litAt = filled(tubes);
        unlitAt = filled(tubes);
        preheatAt = filled(tubes);
        seed = new int[tubes];
        int base = (int) (positionSeed ^ (positionSeed >>> 32)) * 0x9E3779B1;
        for (int i = 0; i < tubes; i++)
            seed[i] = base + i * 0x6C8E9CF5;
    }

    private static float[] filled(int n) {
        float[] values = new float[n];
        Arrays.fill(values, -1.0e6f);
        return values;
    }
}
