package au.pgsparky.strip.fixture;

import au.pgsparky.block.LampState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class StripLamp {
    private StripLamp() {}

    public static final EnumProperty<LampState> PROPERTY = EnumProperty.create("lamp", LampState.class);
}
