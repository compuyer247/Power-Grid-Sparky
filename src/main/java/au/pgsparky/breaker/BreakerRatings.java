package au.pgsparky.breaker;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class BreakerRatings {
    private BreakerRatings() {}

    public static final int[] AMPS = {6, 10, 16, 20, 25, 32, 40, 50, 63};
    public static final int DEFAULT = 16;

    public static int clamp(int amps) {
        for (int rating : AMPS)
            if (rating >= amps)
                return rating;
        return AMPS[AMPS.length - 1];
    }

    public static int next(int amps, boolean back) {
        int i = indexOf(clamp(amps));
        int n = AMPS.length;
        return AMPS[((back ? i - 1 : i + 1) % n + n) % n];
    }

    private static int indexOf(int rating) {
        for (int i = 0; i < AMPS.length; i++)
            if (AMPS[i] == rating)
                return i;
        return 2;
    }

    public static String label(int amps) {
        return "C" + amps;
    }

    public static MutableComponent amps(int amps) {
        return Component.translatable("pgsparky.breaker.amps", amps);
    }
}
