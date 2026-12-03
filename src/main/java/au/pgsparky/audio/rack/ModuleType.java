package au.pgsparky.audio.rack;

import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public enum ModuleType {
    DEAS("deas_commercial", 2, 55f, DeasModule::new),
    AUDIO_PLAYER("audio_player", 1, 20f, PlayerModule::new),
    MIXER("rack_mixer", 1, 10f, MixerModule::new),
    COMMERCIAL_AMP("commercial_amp", 2, 15f, CommercialAmpModule::new),

    COMMERCIAL_AMP_120("commercial_amp_120", 1, 8f, CommercialAmpModule::small),
    POWER_AMP("power_amp", 2, 30f, PowerAmpModule::new),
    EAS("eas_controller", 1, 10f, EasModule::new),
    UPS("emergency_ups", 2, 10f, UpsModule::new),
    EAS_ENCODER("eas_encoder", 2, 25f, EasEncoderModule::new);

    private final String id;
    private final int units;
    private final float idleWatts;
    private final Supplier<RackModule> factory;

    ModuleType(String id, int units, float idleWatts, Supplier<RackModule> factory) {
        this.id = id;
        this.units = units;
        this.idleWatts = idleWatts;
        this.factory = factory;
    }

    public String id() {
        return id;
    }

    public int units() {
        return units;
    }

    public float idleWatts() {
        return idleWatts;
    }

    public RackModule create() {
        return factory.get();
    }

    @Nullable
    public static ModuleType byId(String id) {
        for (ModuleType type : values())
            if (type.id.equals(id))
                return type;
        return null;
    }
}
