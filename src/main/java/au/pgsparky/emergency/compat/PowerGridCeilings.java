package au.pgsparky.emergency.compat;

import au.pgsparky.tile.CeilingTiles;
import au.pgsparky.tile.TileRegistry;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedBlocks;

public final class PowerGridCeilings {
   private PowerGridCeilings() {
   }

   public static boolean isEmptyCeilingTile(BlockState state) {
      return state.is(ModdedBlocks.CEILING_TILE.get()) || state.is(TileRegistry.LIGHT_CEILING_TILE.get());
   }

   public static BlockState fitInto(BlockState light, BlockState tile) {
      return CeilingTiles.fittedInto(light, tile);
   }
}
