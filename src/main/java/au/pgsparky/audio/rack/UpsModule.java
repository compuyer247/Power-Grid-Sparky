package au.pgsparky.audio.rack;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

public class UpsModule extends RackModule {
    public static final double CAPACITY_JOULES = 72_000;
    public static final float RATED_WATTS = 500f;
    public static final float CHARGE_WATTS = 100f;
    private static final double SECONDS_PER_TICK = 0.05;
    private static final int PROTECT_TICKS = 100;

    private double charge;
    private boolean onMains;
    private int protectTicks;
    private float loadWatts;

    public UpsModule() {
        super(ModuleType.UPS);
    }

    public void update(boolean mainsOk, double load) {
        onMains = mainsOk;
        loadWatts = (float) load;
        if (protectTicks > 0)
            protectTicks--;
        if (mainsOk) {
            charge = Math.min(CAPACITY_JOULES, charge + CHARGE_WATTS * SECONDS_PER_TICK);
        } else if (charge > 0) {
            if (load > RATED_WATTS * 1.25f)
                protectTicks = PROTECT_TICKS;
            if (protectTicks == 0)
                charge = Math.max(0, charge - load * SECONDS_PER_TICK);
        }
    }

    public boolean canSupply() {
        return charge > 0 && protectTicks == 0;
    }

    boolean isCharging() {
        return onMains && charge < CAPACITY_JOULES;
    }

    public double charge() {
        return charge;
    }

    public void setCharge(double joules) {
        charge = Math.max(0, Math.min(CAPACITY_JOULES, joules));
    }

    public boolean isProtecting() {
        return protectTicks > 0;
    }

    @Override
    protected String statusKey() {
        if (protectTicks > 0)
            return "gridaudio.ups.status.protect";
        if (onMains)
            return "gridaudio.ups.status.mains";
        return charge > 0 ? "gridaudio.ups.status.battery" : "gridaudio.ups.status.empty";
    }

    @Override
    protected int[] statusArgs() {
        return new int[]{(int) Math.round(charge / CAPACITY_JOULES * 100), Math.round(loadWatts)};
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble("Charge", charge);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        charge = tag.getDouble("Charge");
    }
}
