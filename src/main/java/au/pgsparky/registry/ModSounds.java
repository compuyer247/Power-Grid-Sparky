package au.pgsparky.registry;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> STARTER = register("fluorescent.starter");

    public static final DeferredHolder<SoundEvent, SoundEvent> STRIKE = register("fluorescent.strike");

    public static final DeferredHolder<SoundEvent, SoundEvent> ENERGIZE = register("fluorescent.energize");

    public static final DeferredHolder<SoundEvent, SoundEvent> OFF = register("fluorescent.off");

    public static final DeferredHolder<SoundEvent, SoundEvent> HUM = register("fluorescent.hum");

    public static final DeferredHolder<SoundEvent, SoundEvent> BURNOUT = register("fluorescent.burnout");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_INSERT = register("fluorescent.tube_insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_REMOVE = register("fluorescent.tube_remove");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(PGSparky.asResource(name)));
    }

    private ModSounds() {}
}
