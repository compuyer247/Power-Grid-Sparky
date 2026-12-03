package au.pgsparky.pole;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;

public final class PoleMount {
    private PoleMount() {}

    public static Direction facing(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite();
    }

    public static boolean canSurvive(LevelReader level, BlockPos pos, Direction facing) {
        return !level.getBlockState(pos.relative(facing.getOpposite())).isAir();
    }
}
