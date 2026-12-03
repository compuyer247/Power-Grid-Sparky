package au.pgsparky.audio.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public final class SpeakerVoicing {
    private static final double BUTTERWORTH_Q = Math.sqrt(0.5);
    private static final double PRESENCE_Q = 1.0;

    private final Biquad[][] chains;
    private final double headroom;
    private final double transformer;
    private final double drive;
    private final int channels;
    private int nextChannel;

    public SpeakerVoicing(SpeakerAcoustics acoustics, double sampleRate, int channels) {
        this.channels = channels;
        this.chains = new Biquad[channels][];
        for (int c = 0; c < channels; c++)
            chains[c] = build(acoustics, sampleRate).toArray(Biquad[]::new);

        this.headroom = Math.pow(10, -acoustics.maxBoostDb() / 20);
        this.transformer = acoustics.colour().transformer();
        this.drive = 1 + 2 * transformer;
    }

    private static List<Biquad> build(SpeakerAcoustics a, double rate) {
        double nyquistGuard = rate * 0.45;
        List<Biquad> chain = new ArrayList<>();
        for (int i = 0; i < a.highPassStages(); i++)
            chain.add(Biquad.highPass(rate, a.highPassHz(), BUTTERWORTH_Q));
        if (a.lowPassHz() < nyquistGuard)
            for (int i = 0; i < a.lowPassStages(); i++)
                chain.add(Biquad.lowPass(rate, a.lowPassHz(), BUTTERWORTH_Q));
        if (a.presenceHz() > 0 && a.presenceHz() < nyquistGuard && a.presenceDb() != 0)
            chain.add(Biquad.peaking(rate, a.presenceHz(), PRESENCE_Q, a.presenceDb()));
        for (SpeakerAcoustics.Peak p : a.colour().peaks())
            if (p.hz() < nyquistGuard && p.db() != 0)
                chain.add(Biquad.peaking(rate, p.hz(), p.q(), p.db()));
        return chain;
    }

    public double process(int channel, double sample) {
        double value = sample * headroom;
        if (transformer > 0) {
            double v = value / 32768.0;
            double saturated = Math.tanh(v * drive) / drive + 0.06 * v * v;
            value = ((1 - transformer) * v + transformer * saturated) * 32768.0;
        }
        for (Biquad stage : chains[channel])
            value = stage.process(value);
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
