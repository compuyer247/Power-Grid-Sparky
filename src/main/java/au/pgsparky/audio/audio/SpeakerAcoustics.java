package au.pgsparky.audio.audio;

public record SpeakerAcoustics(double highPassHz, int highPassStages, double lowPassHz, int lowPassStages,
                               double presenceHz, double presenceDb, double range, double referenceDistance,
                               float coneInner, float coneOuter, float outerGain, float outerGainHf,
                               double fullDistance, double nearLevel, Colour colour) {
    public record Peak(double hz, double db, double q) {}

    public record Colour(java.util.List<Peak> peaks, double transformer) {
        public static final Colour NONE = new Colour(java.util.List.of(), 0);

        public Colour {
            peaks = java.util.List.copyOf(peaks);
        }
    }

    public SpeakerAcoustics(double highPassHz, int highPassStages, double lowPassHz, int lowPassStages,
                            double presenceHz, double presenceDb, double range, double referenceDistance,
                            float coneInner, float coneOuter, float outerGain, float outerGainHf) {
        this(highPassHz, highPassStages, lowPassHz, lowPassStages, presenceHz, presenceDb, range, referenceDistance,
                coneInner, coneOuter, outerGain, outerGainHf, referenceDistance, 1, Colour.NONE);
    }

    public double maxBoostDb() {
        double max = Math.max(0, presenceDb);
        for (Peak p : colour.peaks())
            max = Math.max(max, p.db());
        return max;
    }

    public static final SpeakerAcoustics CEILING_100V =
            new SpeakerAcoustics(105, 2, 11000, 2, 2400, 3, 20, 8, 100, 220, 0.4f, 0.2f, 3, 0.8,
                    new Colour(java.util.List.of(
                            new Peak(190, 2.5, 1.4),
                            new Peak(420, -2, 1.2),
                            new Peak(1100, 2, 1.8),
                            new Peak(5500, 2.5, 2.5)),
                            0.35));

    public static final SpeakerAcoustics WALL_100V =
            new SpeakerAcoustics(150, 2, 9500, 2, 3000, 3.5, 36, 3, 90, 220, 0.35f, 0.18f, 3, 1,
                    new Colour(java.util.List.of(
                            new Peak(260, -1.5, 1.0),
                            new Peak(800, 3, 1.6),
                            new Peak(6500, -3, 1.0)),
                            0.45));

    public static final SpeakerAcoustics WALL_8OHM =
            new SpeakerAcoustics(60, 1, 19000, 1, 0, 0, 40, 3.5, 100, 240, 0.45f, 0.3f);

    public static final SpeakerAcoustics PA =
            new SpeakerAcoustics(50, 1, 17000, 1, 2800, 3.5, 96, 8, 75, 200, 0.25f, 0.1f);

    public static final SpeakerAcoustics SUBWOOFER =
            new SpeakerAcoustics(28, 1, 110, 2, 0, 0, 64, 6, 360, 360, 1f, 1f);

    public boolean omnidirectional() {
        return coneInner >= 360;
    }

    public float gainAt(double distance) {
        if (distance >= range)
            return 0f;
        if (distance <= fullDistance)
            return 1f;
        if (distance <= referenceDistance)
            return (float) (1 - (1 - nearLevel) * (distance - fullDistance) / (referenceDistance - fullDistance));
        double near = referenceDistance / distance;
        double floor = referenceDistance / range;
        return (float) (nearLevel * Math.max(0, (near - floor) / (1 - floor)));
    }
}
