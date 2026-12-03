package au.pgsparky.tile;

import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;
import org.patryk3211.powergrid.general.ceilingtile.CeilingTileBlock;

import java.util.List;
import java.util.function.Predicate;

public class LightCeilingTileBlock extends CeilingTileBlock {
    public static final int PLACEMENT_HELPER = PlacementHelpers.register(new PlacementHelper());

    public LightCeilingTileBlock(Properties properties) {
        super(properties);
    }

    public static boolean extendCeiling(Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || !player.mayBuild())
            return false;
        var stack = player.getMainHandItem();
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (!helper.matchesItem(stack))
            return false;
        helper.getOffset(player, level, state, pos, hit).placeInWorld(level, (BlockItem) stack.getItem(), player, hand, hit);
        return true;
    }

    @MethodsReturnNonnullByDefault
    private static class PlacementHelper implements IPlacementHelper {
        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.is(TileRegistry.LIGHT_CEILING_TILE_ITEM.get());
        }

        @Override
        public Predicate<BlockState> getStatePredicate() {
            return s -> s.getBlock() instanceof CeilingBlock;
        }

        @Override
        public PlacementOffset getOffset(Player player, Level world, BlockState state, BlockPos pos, BlockHitResult ray) {
            List<Direction> directions = IPlacementHelper.orderedByDistanceExceptAxis(pos, ray.getLocation(),
                    ray.getDirection().getAxis(), dir -> dir.getAxis() != Direction.Axis.Y && world.getBlockState(pos.relative(dir)).canBeReplaced());
            if (directions.isEmpty())
                return PlacementOffset.fail();
            return PlacementOffset.success(pos.relative(directions.get(0)),
                    s -> TileRegistry.LIGHT_CEILING_TILE.get().defaultBlockState());
        }
    }
}
