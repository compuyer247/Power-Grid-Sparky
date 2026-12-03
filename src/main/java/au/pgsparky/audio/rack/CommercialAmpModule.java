package au.pgsparky.audio.rack;

import au.pgsparky.audio.content.AudioLines;

public class CommercialAmpModule extends AmpModule {
    public static final float RATED_WATTS = 400f;

    public static final float SMALL_RATED_WATTS = 150f;

    private static final float OUTPUT_OHMS = 0.3f;

    private static final float CLIP_START = 0.8f;

    public static final float PROTECT_OVER_WATTS = 50f;

    private static final float MAX_CLIP = 4f;

    public record Panel(Knob level, float signalX, float signalY, float protectX, float protectY) {}

    private static final Panel PANEL_2U = new Panel(new Knob(187, 56, 14), 24, 46, 24, 76);
    private static final Panel PANEL_1U = new Panel(new Knob(196, 30, 11), 62, 19, 62, 43);

    private final float ratedWatts;
    private final Panel panel;
    private boolean busOn;
    private boolean fireMuted;
    private boolean onBattery;

    public CommercialAmpModule() {
        this(ModuleType.COMMERCIAL_AMP, RATED_WATTS);
    }

    public CommercialAmpModule(ModuleType type, float ratedWatts) {
        super(type, 1);
        this.ratedWatts = ratedWatts;
        this.panel = type.units() == 1 ? PANEL_1U : PANEL_2U;
    }

    public static CommercialAmpModule small() {
        return new CommercialAmpModule(ModuleType.COMMERCIAL_AMP_120, SMALL_RATED_WATTS);
    }

    public float ratedWatts() {
        return ratedWatts;
    }

    public Panel panel() {
        return panel;
    }

    @Override
    protected java.util.List<Knob> levelKnobs() {
        return java.util.List.of(panel.level());
    }

    @Override
    protected double ratedVolts() {
        return AudioLines.LINE_VOLTS;
    }

    @Override
    public float outputOhms() {
        return OUTPUT_OHMS * RATED_WATTS / ratedWatts;
    }

    @Override
    public double tripAmps() {
        return protectWatts() / AudioLines.LINE_VOLTS;
    }

    public float protectWatts() {
        return ratedWatts + PROTECT_OVER_WATTS;
    }

    @Override
    protected boolean overloaded(int channel, double volts, double amps) {
        double b = boost();
        return volts * amps * b * b > protectWatts();
    }

    @Override
    public float clip(int channel) {
        return clipFor(demandWatts(0), ratedWatts);
    }

    public static float clipFor(float watts, float rated) {
        float start = rated * CLIP_START;
        if (watts <= start)
            return 1f;
        float over = Math.min(1f, (watts - start) / (rated + PROTECT_OVER_WATTS - start));
        return 1f + (MAX_CLIP - 1f) * (float) Math.pow(over, 1.5);
    }

    public boolean isClipping() {
        return busOn && !isProtecting(0) && !fireMuted && demandWatts(0) >= ratedWatts * 0.95f;
    }

    @Override
    protected double targetVolts(int channel, ServerRackBlockEntity rack) {
        busOn = isPowered();
        fireMuted = rack.isFireInput();
        onBattery = rack.isOnBattery();

        if (!busOn || isProtecting(0) || fireMuted)
            return 0;
        return AudioLines.LINE_VOLTS * gains[0] / (double) MAX_GAIN_STEPS;
    }

    @Override
    protected boolean blocksVoice(ServerRackBlockEntity rack) {
        return rack.isFireInput();
    }

    public boolean isFireMuted() {
        return fireMuted;
    }

    @Override
    protected String statusKey() {
        if (!busOn)
            return "gridaudio.module.status.no_power";
        if (isProtecting(0))
            return "gridaudio.amp.status.protect";
        if (fireMuted)
            return "gridaudio.amp.status.fire_mute";
        if (isClipping())
            return "gridaudio.amp.status.clip";
        if (onBattery)
            return "gridaudio.amp.status.battery";
        return "gridaudio.amp.status.ok";
    }

    @Override
    protected int[] statusArgs() {
        return new int[]{Math.round(demandWatts(0)), Math.round(ratedWatts), gainPercent(0)};
    }
}
