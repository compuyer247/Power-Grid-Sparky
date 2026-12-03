package au.pgsparky.powerpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public interface IPowerOutlets {
    int outletIndexAt(BlockState state, BlockPos pos, Vec3 hit);

    TerminalBoundingBox outletBox(BlockState state, int outlet);

    Direction plugFacing(BlockState state);
}
