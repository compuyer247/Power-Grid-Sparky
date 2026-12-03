package au.pgsparky.strip.fixture;

import au.pgsparky.block.TubeMount;
import au.pgsparky.strip.fixture.strip.StripPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

public final class StripRuns {
    private StripRuns() {}

    public static Direction.Axis other(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    public static boolean isRunOn(Block block, BlockState state, Direction.Axis axis) {
        return state.is(block) && state.getValue(HORIZONTAL_AXIS) == axis && !TubeMount.of(state).onWall();
    }

    public static boolean joins(Block block, BlockGetter level, BlockPos pos, Direction.Axis axis) {
        for(var sign : Direction.AxisDirection.values()) {
            if(isRunOn(block, level.getBlockState(pos.relative(Direction.get(sign, axis))), axis))
                return true;
        }
        return false;
    }

    public static Direction.Axis align(Block block, BlockGetter level, BlockPos pos, Direction.Axis preferred) {
        if(!joins(block, level, pos, preferred) && joins(block, level, pos, other(preferred)))
            return other(preferred);
        return preferred;
    }

    public static BlockState withPart(Block block, BlockState state, BlockGetter level, BlockPos pos) {
        var axis = TubeMount.runAxis(state);
        boolean neg = TubeMount.sameRun(state, level.getBlockState(pos.relative(axis, -1)));
        boolean posi = TubeMount.sameRun(state, level.getBlockState(pos.relative(axis, 1)));
        return state.setValue(StripPart.PROPERTY, StripPart.of(neg, posi));
    }
}
