package au.pgsparky.led;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum LedLight implements StringRepresentable {
    OFF("off", 0),

    DIM("dim", 10),
    ON("on", 15);

    public static final EnumProperty<LedLight> PROPERTY = EnumProperty.create("led", LedLight.class);

    private final String name;
    private final int lightLevel;

    LedLight(String name, int lightLevel) {
        this.name = name;
        this.lightLevel = lightLevel;
    }

    public int lightLevel() {
        return lightLevel;
    }

    public boolean isLit() {
        return this != OFF;
    }

    public int powerLevel() {
        return switch(this) {
            case ON -> 2;
            case DIM -> 1;
            case OFF -> 0;
        };
    }

    public float brightness() {
        return switch(this) {
            case ON -> 1f;
            case DIM -> 0.45f;
            case OFF -> 0f;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
