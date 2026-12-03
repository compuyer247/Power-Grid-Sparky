package au.pgsparky.audio.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class LowPassFilter {
    private static final int STAGES = 2;
    private static final double Q = Math.sqrt(0.5);

    private final double b0, b1, b2, a1, a2;
    private final double[][] delay;
    private final int channels;
    private int nextChannel;

    public LowPassFilter(double sampleRate, double cutoff, int channels) {
        double w = 2 * Math.PI * cutoff / sampleRate;
        double cos = Math.cos(w);
        double alpha = Math.sin(w) / (2 * Q);
        double a0 = 1 + alpha;
        b0 = (1 - cos) / 2 / a0;
        b1 = (1 - cos) / a0;
        b2 = b0;
        a1 = -2 * cos / a0;
        a2 = (1 - alpha) / a0;
        this.channels = channels;
        delay = new double[channels][STAGES * 2];
    }

    private double process(int channel, double input) {
        double[] d = delay[channel];
        double value = input;
        for (int stage = 0; stage < STAGES; stage++) {
            int i = stage * 2;
            double output = b0 * value + d[i];
            d[i] = b1 * value - a1 * output + d[i + 1];
            d[i + 1] = b2 * value - a2 * output;
            value = output;
        }
        return value;
    }

    public void processPcm16(ByteBuffer buffer, ByteOrder order) {
        ByteBuffer view = buffer.duplicate().order(order);
        for (int i = buffer.position(); i + 1 < buffer.limit(); i += 2) {
            double output = process(nextChannel, view.getShort(i));
            view.putShort(i, (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(output))));
            nextChannel = (nextChannel + 1) % channels;
        }
    }
}
