package au.pgsparky.audio.eas;

import java.util.Random;

public final class EasSequence {
    public static final int SAMPLE_RATE = 44100;
    public static final double MARK_HZ = 2083.0 + 1.0 / 3;
    public static final double SPACE_HZ = 1562.5;
    public static final double ATTENTION_LOW_HZ = 853;
    public static final double ATTENTION_HIGH_HZ = 960;
    private static final double BAUD = 520.0 + 5.0 / 6;
    private static final double ATTENTION_SECONDS = 8;
    private static final double GAP_SECONDS = 1;
    private static final double LEAD_SECONDS = 0.5;

    private static final int HEADER_BYTES = 64;
    private static final int EOM_BYTES = 20;

    private static final String SAFE = "ABCDEFGHIJKLMOPQRSTUVWXY0123456789-+";

    public record Rendered(short[] pcm, double attentionStart, double voiceStart, double eomStart) {
        public double seconds() {
            return pcm.length / (double) SAMPLE_RATE;
        }
    }

    public static Rendered render(EasMessage message, short[] voice) {
        Writer out = new Writer();
        out.silence(LEAD_SECONDS);
        for (int i = 0; i < 3; i++) {
            out.burst(payload(message, true));
            out.silence(GAP_SECONDS);
        }
        double attention = out.seconds();
        out.attention(ATTENTION_SECONDS);
        out.silence(GAP_SECONDS);
        double voiceStart = out.seconds();
        out.voice(voice);
        out.silence(GAP_SECONDS);
        double eom = out.seconds();
        for (int i = 0; i < 3; i++) {
            out.burst(payload(message, false));
            out.silence(GAP_SECONDS);
        }
        return new Rendered(out.toArray(), attention, voiceStart, eom);
    }

    public static final double VOICE_LEVEL = 0.21;

    private static final double ATTENTION_AMPLITUDE = 0.17;
    private static final double BURST_AMPLITUDE = 0.26;
    private static final double LIMIT_KNEE = 0.6;

    public static double activeRms(short[] pcm) {
        int window = SAMPLE_RATE / 50;
        double[] powers = new double[pcm.length / window];
        double loudest = 0;
        for (int w = 0; w < powers.length; w++) {
            double sum = 0;
            for (int i = w * window; i < (w + 1) * window; i++) {
                double s = pcm[i] / 32768.0;
                sum += s * s;
            }
            powers[w] = sum / window;
            loudest = Math.max(loudest, powers[w]);
        }

        double gate = loudest * 0.0025, total = 0;
        int active = 0;
        for (double p : powers)
            if (p > gate) {
                total += p;
                active++;
            }
        return active == 0 ? 0 : Math.sqrt(total / active);
    }

    private static double voiceGain(short[] voice) {
        double rms = activeRms(voice);
        return rms <= 1e-6 ? 1 : VOICE_LEVEL / rms;
    }

    private static double softLimit(double x) {
        double a = Math.abs(x);
        if (a <= LIMIT_KNEE)
            return x;
        double over = (a - LIMIT_KNEE) / (1 - LIMIT_KNEE);
        return Math.signum(x) * (LIMIT_KNEE + (1 - LIMIT_KNEE) * Math.tanh(over));
    }

    public static byte[] payload(EasMessage message, boolean header) {
        Random random = new Random(message.sound().toString().hashCode() * 31L + (header ? 1 : 2));
        byte[] bytes = new byte[header ? HEADER_BYTES : EOM_BYTES];
        for (int i = 0; i < bytes.length; i++)
            bytes[i] = (byte) SAFE.charAt(random.nextInt(SAFE.length()));
        return bytes;
    }

    private static final class Writer {
        private short[] data = new short[SAMPLE_RATE * 60];
        private int length;
        private double phase;

        void put(double value) {
            if (length == data.length)
                data = java.util.Arrays.copyOf(data, data.length * 2);
            data[length++] = (short) Math.round(Math.max(-1, Math.min(1, value)) * Short.MAX_VALUE);
        }

        double seconds() {
            return length / (double) SAMPLE_RATE;
        }

        void silence(double seconds) {
            for (int i = 0; i < (int) (seconds * SAMPLE_RATE); i++)
                put(0);
        }

        void burst(byte[] bytes) {
            int bits = bytes.length * 8;
            int total = (int) Math.round(bits * SAMPLE_RATE / BAUD);
            int edge = SAMPLE_RATE / 500;
            for (int n = 0; n < total; n++) {
                int bit = (int) (n * BAUD / SAMPLE_RATE);
                boolean mark = ((bytes[Math.min(bit / 8, bytes.length - 1)] >> (bit % 8)) & 1) == 1;
                phase += (mark ? MARK_HZ : SPACE_HZ) / SAMPLE_RATE;
                double fade = Math.min(1, Math.min(n, total - n) / (double) edge);
                put(Math.sin(2 * Math.PI * phase) * BURST_AMPLITUDE * fade);
            }
        }

        void attention(double seconds) {
            int total = (int) (seconds * SAMPLE_RATE);
            int edge = SAMPLE_RATE / 100;
            for (int n = 0; n < total; n++) {
                double t = n / (double) SAMPLE_RATE;
                double fade = Math.min(1, Math.min(n, total - n) / (double) edge);
                put((Math.sin(2 * Math.PI * ATTENTION_LOW_HZ * t) + Math.sin(2 * Math.PI * ATTENTION_HIGH_HZ * t)) * ATTENTION_AMPLITUDE * fade);
            }
        }

        void voice(short[] voice) {
            double gain = voiceGain(voice);
            for (short sample : voice)
                put(softLimit(sample / (double) Short.MAX_VALUE * gain));
        }

        short[] toArray() {
            return java.util.Arrays.copyOf(data, length);
        }
    }

    private EasSequence() {}
}
