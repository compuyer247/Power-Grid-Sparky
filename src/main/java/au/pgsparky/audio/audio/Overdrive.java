package au.pgsparky.audio.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class Overdrive {
    public static void apply(ByteBuffer pcm, float drive) {
        ByteBuffer view = pcm.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        for (int i = pcm.position(); i + 1 < pcm.limit(); i += 2)
            view.putShort(i, (short) Math.round(shape(view.getShort(i) / 32768.0, drive) * 32767));
    }

    public static double shape(double x, double drive) {
        return Math.tanh(x * drive) / Math.tanh(drive);
    }

    public static void applyAmpClip(ByteBuffer pcm, float clip) {
        ByteBuffer view = pcm.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        for (int i = pcm.position(); i + 1 < pcm.limit(); i += 2)
            view.putShort(i, (short) Math.round(ampClip(view.getShort(i) / 32768.0, clip) * 32767));
    }

    private static final double RAIL_KNEE = 6;

    private static final double RAIL = 0.8;

    public static double ampClip(double x, double clip) {
        double v = x * clip / RAIL;
        double flattened = v / Math.pow(1 + Math.pow(Math.abs(v), RAIL_KNEE), 1 / RAIL_KNEE);

        return flattened * RAIL / Math.sqrt(clip);
    }

    private Overdrive() {}
}
