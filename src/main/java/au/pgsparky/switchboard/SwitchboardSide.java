package au.pgsparky.switchboard;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

public enum SwitchboardSide implements StringRepresentable {
    LEFT("left"),
    RIGHT("right");

    private final String name;

    SwitchboardSide(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public SwitchboardSide opposite() {
        return this == LEFT ? RIGHT : LEFT;
    }

    public static Direction rightOf(Direction facing) {
        return facing.getCounterClockWise();
    }

    public Direction towardsOther(Direction facing) {
        return this == LEFT ? rightOf(facing) : rightOf(facing).getOpposite();
    }
}
