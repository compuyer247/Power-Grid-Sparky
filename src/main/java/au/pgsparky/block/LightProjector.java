package au.pgsparky.block;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LightProjector {
    private static final int PROJECT_AFTER_TICKS = 8;

    private int litTicks;

    private int projected = -1;

    public void tick(BlockEntity be, int power) {
        if (projected < 0 && power > 0) {
            litTicks = PROJECT_AFTER_TICKS;
        }
        litTicks = power > 0 ? litTicks + 1 : 0;
        int wanted = litTicks >= PROJECT_AFTER_TICKS ? power : 0;
        if (wanted != projected) {
            project(be, wanted);
            projected = wanted;
        }
    }

    public void lazyTick(BlockEntity be) {
        if (projected > 0)
            project(be, projected);
    }

    public void remove(BlockEntity be) {
        if (projected > 0)
            project(be, 0);
        projected = 0;
    }

    private static void project(BlockEntity be, int power) {
        var level = be.getLevel();
        if (level == null || level.isClientSide)
            return;
        int range = SparkyConfig.get(SparkyConfig.SERVER.projectionRange);
        if (be.getBlockState().getBlock() instanceof IProjectsLight fixture)
            range = fixture.projectionRange(range);
        Block lightBlock = ModBlocks.PROJECTED_LIGHT.get();
        boolean bright = power >= 2;
        BlockState light = lightBlock.defaultBlockState().setValue(ProjectedLightBlock.BRIGHT, bright);
        BlockPos.MutableBlockPos cursor = be.getBlockPos().mutable();
        for (int i = 0; i < range; i++) {
            cursor.move(Direction.DOWN);
            if (!level.isLoaded(cursor))
                return;
            BlockState state = level.getBlockState(cursor);
            if (state.is(lightBlock)) {
                if (power == 0)
                    level.setBlock(cursor.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                else if (state.getValue(ProjectedLightBlock.BRIGHT) != bright)
                    level.setBlock(cursor.immutable(), light, Block.UPDATE_ALL);
            } else if (state.isAir()) {
                if (power > 0)
                    level.setBlock(cursor.immutable(), light, Block.UPDATE_ALL);
            } else {
                return;
            }
        }
    }
}
