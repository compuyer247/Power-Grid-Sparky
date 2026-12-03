package au.pgsparky.block;

import net.minecraft.util.StringRepresentable;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;

public enum LampState implements StringRepresentable {
    EMPTY("empty"),

    OFF("off"),

    PREHEAT("preheat"),

    DIM("dim"),

    ON("on"),

    DEAD("dead");

    private final String name;

    LampState(String name) {
        this.name = name;
    }

    public boolean isLit() {
        return this == ON || this == DIM;
    }

    public int lightLevel() {
        return switch (this) {
            case ON -> ILightBulb.LIGHT_LEVEL_FULL_POWER;
            case DIM -> ILightBulb.LIGHT_LEVEL_LOW_POWER;
            default -> 0;
        };
    }

    public int powerLevel() {
        return switch (this) {
            case ON -> 2;
            case DIM -> 1;
            default -> 0;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
