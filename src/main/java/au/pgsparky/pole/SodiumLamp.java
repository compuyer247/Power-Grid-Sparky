package au.pgsparky.pole;

import au.pgsparky.led.LedLight;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class SodiumLamp {
    public enum Phase { OFF, IGNITING, WARMING, ON, COOLING }

    public enum Event { NONE, IGNITE, STRIKE, OUT }

    public static final double STRIKE_RATIO = 0.85;
    public static final double DROPOUT_RATIO = 0.6;
    public static final int IGNITE_TICKS = 14;
    public static final int WARM_TICKS = 400;
    public static final int RESTRIKE_TICKS = 160;
    private static final int DROPOUT_TICKS = 6;

    private final RandomSource random;
    private Phase phase = Phase.OFF;
    private int timer;

    private float warmth;
    private int lowTicks;
    private double ratio;

    public SodiumLamp(RandomSource random) {
        this.random = random;
    }

    public Phase phase() {
        return phase;
    }

    public float warmth() {
        return warmth;
    }

    public Event tick(double ratio) {
        this.ratio = ratio;
        timer++;
        switch (phase) {
            case OFF -> {
                if (ratio >= STRIKE_RATIO) {
                    go(Phase.IGNITING);
                    return Event.IGNITE;
                }
            }
            case IGNITING -> {
                if (ratio < DROPOUT_RATIO) {
                    go(Phase.OFF);
                } else if (timer >= IGNITE_TICKS) {
                    go(Phase.WARMING);
                    warmth = 0;
                    return Event.STRIKE;
                }
            }
            case WARMING, ON -> {
                if (droppedOut(ratio)) {
                    go(Phase.COOLING);
                    return Event.OUT;
                }
                if (phase == Phase.WARMING) {
                    warmth = Math.min(1f, warmth + (float) Mth.clamp(ratio, 0.6, 1.2) / WARM_TICKS);
                    if (warmth >= 1f)
                        go(Phase.ON);
                }
            }
            case COOLING -> {
                warmth = Math.max(0f, warmth - 1f / RESTRIKE_TICKS);
                if (timer >= RESTRIKE_TICKS)
                    go(Phase.OFF);
            }
        }
        return Event.NONE;
    }

    private boolean droppedOut(double ratio) {
        if (ratio <= 0.05)
            return true;
        lowTicks = ratio < DROPOUT_RATIO ? lowTicks + 1 : 0;
        return lowTicks >= DROPOUT_TICKS;
    }

    private void go(Phase next) {
        phase = next;
        timer = 0;
        lowTicks = 0;
    }

    public boolean drawsPower() {
        return phase == Phase.IGNITING || phase == Phase.WARMING || phase == Phase.ON;
    }

    public float brightness() {
        return switch (phase) {
            case IGNITING -> random.nextFloat() < 0.3f ? 0.06f : 0f;
            case WARMING -> 0.08f + 0.92f * (float) Math.pow(warmth, 1.6);
            case ON -> (float) Mth.clamp(0.75 + 0.25 * ratio, 0.85, 1.05);
            default -> 0f;
        };
    }

    public LedLight light() {
        float b = brightness();
        if (phase == Phase.ON || b >= 0.6f)
            return LedLight.ON;
        return phase == Phase.WARMING ? LedLight.DIM : LedLight.OFF;
    }

    public void resumeLit() {
        go(Phase.ON);
        warmth = 1f;
    }

    public void write(CompoundTag tag) {
        tag.putString("Phase", phase.name());
        tag.putInt("Timer", timer);
        tag.putFloat("Warmth", warmth);
    }

    public boolean read(CompoundTag tag) {
        try {
            phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException e) {
            phase = Phase.OFF;
        }
        timer = tag.getInt("Timer");
        warmth = tag.getFloat("Warmth");
        boolean lit = phase == Phase.WARMING || phase == Phase.ON;
        if (lit) {
            phase = Phase.OFF;
        }
        return lit;
    }
}
