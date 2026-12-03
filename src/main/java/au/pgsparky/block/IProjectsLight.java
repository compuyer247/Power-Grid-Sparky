package au.pgsparky.block;

import net.minecraft.world.level.block.state.BlockState;

public interface IProjectsLight {
    boolean isProjecting(BlockState state);

    default int projectionRange(int configured) {
        return configured;
    }

    int MAX_RANGE_MULTIPLIER = 2;
}
