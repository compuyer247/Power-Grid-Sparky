package au.pgsparky.led;

import au.pgsparky.config.SparkyConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

public class LedDriver {
    public enum Phase { OFF, STARTING, ON, BROWNOUT, PROTECT }

    public enum Event { NONE, STARTED, FAULT, HICCUP }

    private final RandomSource random;

    private Phase phase = Phase.OFF;
    private LedLight light = LedLight.OFF;
    private int timer;
    private int lowTicks;
    private int overTicks;
    private int flashTicks;

    public LedDriver(RandomSource random) {
        this.random = random;
    }

    public Phase phase() {
        return phase;
    }

    public LedLight light() {
        return light;
    }

    public boolean drawsPower() {
        return phase == Phase.ON || phase == Phase.BROWNOUT || phase == Phase.STARTING;
    }

    public Event tick(double ratio) {
        var cfg = SparkyConfig.SERVER;
        double regulate = SparkyConfig.get(cfg.ledRegulateVoltage);
        double cutout = Math.min(SparkyConfig.get(cfg.ledCutoutVoltage), regulate);
        double over = SparkyConfig.get(cfg.ledOverVoltage);

        if(phase != Phase.PROTECT) {
            overTicks = ratio > over ? overTicks + 1 : 0;
            if(overTicks >= 10) {
                phase = Phase.PROTECT;
                light = LedLight.OFF;
                timer = 20 + random.nextInt(9);
                flashTicks = 0;
                overTicks = 0;
                return Event.FAULT;
            }
        }

        switch(phase) {
            case PROTECT -> {
                if(ratio < cutout) {
                    phase = Phase.OFF;
                    light = LedLight.OFF;
                    flashTicks = 0;
                } else if(flashTicks > 0) {
                    if(--flashTicks == 0) {
                        light = LedLight.OFF;
                        if(ratio <= over * 0.95 && ratio >= cutout) {
                            phase = Phase.ON;
                            light = LedLight.ON;
                        } else {
                            timer = 20 + random.nextInt(9);
                        }
                    }
                } else if(--timer <= 0) {
                    flashTicks = 2;
                    light = ratio >= cutout ? LedLight.ON : LedLight.OFF;
                    return light.isLit() ? Event.HICCUP : Event.NONE;
                }
            }
            case OFF -> {
                light = LedLight.OFF;
                if(ratio >= regulate) {
                    phase = Phase.STARTING;
                    timer = 2 + random.nextInt(Math.max(1, SparkyConfig.get(cfg.ledMaxStartDelay) - 1));
                }
            }
            case STARTING -> {
                light = LedLight.OFF;
                if(ratio < cutout) {
                    phase = Phase.OFF;
                } else if(--timer <= 0) {
                    phase = ratio >= regulate ? Phase.ON : Phase.BROWNOUT;
                    light = ratio >= regulate ? LedLight.ON : LedLight.DIM;
                    return Event.STARTED;
                }
            }
            case ON -> {
                if(dropped(ratio, cutout))
                    break;
                if(ratio < regulate) {
                    phase = Phase.BROWNOUT;
                    light = LedLight.DIM;
                    break;
                }
                light = LedLight.ON;
            }
            case BROWNOUT -> {
                if(dropped(ratio, cutout))
                    break;

                if(ratio >= regulate + 0.02) {
                    phase = Phase.ON;
                    light = LedLight.ON;
                    break;
                }
                light = LedLight.DIM;
            }
        }
        return Event.NONE;
    }

    private boolean dropped(double ratio, double cutout) {
        if(ratio >= cutout) {
            lowTicks = 0;
            return false;
        }
        if(++lowTicks < 3)
            return false;
        lowTicks = 0;
        phase = Phase.OFF;
        light = LedLight.OFF;
        return true;
    }

    public void resumeLit() {
        phase = Phase.ON;
        light = LedLight.ON;
    }

    public void write(CompoundTag tag) {
        tag.putBoolean("Lit", phase == Phase.ON || phase == Phase.BROWNOUT);
    }

    public boolean read(CompoundTag tag) {
        return tag.getBoolean("Lit");
    }
}
