package au.pgsparky.strip.fixture.strip;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum StripPart implements StringRepresentable {
    SINGLE("single"),
    START("start"),
    MIDDLE("middle"),
    END("end");

    public static final EnumProperty<StripPart> PROPERTY = EnumProperty.create("part", StripPart.class);

    private final String name;

    StripPart(String name) {
        this.name = name;
    }

    public static StripPart of(boolean joinedNegative, boolean joinedPositive) {
        if(joinedNegative && joinedPositive)
            return MIDDLE;
        if(joinedPositive)
            return START;
        if(joinedNegative)
            return END;
        return SINGLE;
    }

    public boolean isController() {
        return this == SINGLE || this == START;
    }

    public boolean hasNegativeNeighbour() {
        return this == MIDDLE || this == END;
    }

    public boolean hasPositiveNeighbour() {
        return this == MIDDLE || this == START;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
