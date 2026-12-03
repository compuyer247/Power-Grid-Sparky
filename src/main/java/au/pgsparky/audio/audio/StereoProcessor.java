package au.pgsparky.audio.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class StereoProcessor {
    private static final double WIDEN_DELAY_SECONDS = 0.012;
    private static final double WIDEN_AMOUNT = 0.5;

    private final StereoRole role;
    private final int channels;
    private final short[] delay;
    private int delayIndex;

    public StereoProcessor(StereoRole role, int channels, int sampleRate) {
        this.role = role;
        this.channels = channels;
        this.delay = new short[Math.max(1, (int) (sampleRate * WIDEN_DELAY_SECONDS))];
    }

    public void process(ByteBuffer in, ByteOrder order, ByteBuffer out) {
        ByteBuffer source = in.duplicate().order(order);
        ByteBuffer target = out.order(order);
        int frameBytes = channels * 2;
        while (source.remaining() >= frameBytes) {
            short first = source.getShort();
            if (channels == 1) {
                target.putShort(widen(first));
            } else {
                short second = source.getShort();
                for (int skip = 2; skip < channels; skip++)
                    source.getShort();
                target.putShort(switch (role) {
                    case LEFT -> first;
                    case RIGHT -> second;
                    case MONO -> (short) ((first + second) / 2);
                });
            }
        }
    }

    private short widen(short input) {
        if (role == StereoRole.MONO)
            return input;
        short delayed = delay[delayIndex];
        delay[delayIndex] = input;
        delayIndex = (delayIndex + 1) % delay.length;
        double side = role == StereoRole.LEFT ? WIDEN_AMOUNT : -WIDEN_AMOUNT;
        return (short) Math.round((input + side * delayed) / (1 + WIDEN_AMOUNT));
    }
}
