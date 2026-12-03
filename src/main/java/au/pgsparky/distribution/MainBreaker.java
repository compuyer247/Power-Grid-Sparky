package au.pgsparky.distribution;

import net.minecraft.util.StringRepresentable;

public enum MainBreaker implements StringRepresentable {
    OFF("off"),
    ON("on"),
    TRIPPED("tripped");

    private final String name;

    MainBreaker(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public static MainBreaker byName(String name) {
        for (MainBreaker state : values())
            if (state.name.equals(name))
                return state;
        return OFF;
    }
}
