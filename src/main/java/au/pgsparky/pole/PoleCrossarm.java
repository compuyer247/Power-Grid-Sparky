package au.pgsparky.pole;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

public enum PoleCrossarm implements StringRepresentable {
    NONE("none", null, false),
    NORTH("north", Direction.NORTH, false),
    EAST("east", Direction.EAST, false),
    SOUTH("south", Direction.SOUTH, false),
    WEST("west", Direction.WEST, false),
    SMALL_NORTH("small_north", Direction.NORTH, true),
    SMALL_EAST("small_east", Direction.EAST, true),
    SMALL_SOUTH("small_south", Direction.SOUTH, true),
    SMALL_WEST("small_west", Direction.WEST, true);

    private final String name;
    @Nullable
    private final Direction side;
    private final boolean small;

    PoleCrossarm(String name, @Nullable Direction side, boolean small) {
        this.name = name;
        this.side = side;
        this.small = small;
    }

    @Nullable
    public Direction side() {
        return side;
    }

    public boolean present() {
        return side != null;
    }

    public boolean small() {
        return small;
    }

    public boolean big() {
        return side != null && !small;
    }

    public PoleCrossarm withSide(Direction side) {
        return on(side, small);
    }

    public static PoleCrossarm on(Direction side, boolean small) {
        return switch (side) {
            case EAST -> small ? SMALL_EAST : EAST;
            case SOUTH -> small ? SMALL_SOUTH : SOUTH;
            case WEST -> small ? SMALL_WEST : WEST;
            default -> small ? SMALL_NORTH : NORTH;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
