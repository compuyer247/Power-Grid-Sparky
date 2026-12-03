package au.pgsparky.emergency.item;

import au.pgsparky.emergency.block.EmergencyBlockEntity;
import au.pgsparky.emergency.block.light.CeilingTileEmergencyLightBlock;
import au.pgsparky.emergency.compat.PowerGridCeilings;
import au.pgsparky.emergency.registry.EmergencyBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

public class EmergencyLightItem extends EmergencyBlockItem {
   public EmergencyLightItem(Block block, Properties properties) {
      super(block, properties);
   }

   public InteractionResult useOn(UseOnContext context) {
      Level level = context.getLevel();
      BlockPos pos = context.getClickedPos();
      Player player = context.getPlayer();
      ItemStack stack = context.getItemInHand();
      BlockState tile = level.getBlockState(pos);
      boolean fitIntoTile = PowerGridCeilings.isEmptyCeilingTile(tile) && (player == null || !player.isSecondaryUseActive());
      if (!fitIntoTile) {
         return super.useOn(context);
      } else if (player != null && !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
         return InteractionResult.FAIL;
      } else {
         if (!level.isClientSide) {
            BlockState fitted = PowerGridCeilings.fitInto(((CeilingTileEmergencyLightBlock)EmergencyBlocks.CEILING_TILE_EMERGENCY_LIGHT.get()).defaultBlockState(), tile);
            level.setBlock(pos, fitted, 3);
            if (level.getBlockEntity(pos) instanceof EmergencyBlockEntity light) {
               light.setCharge((double)getCharge(stack));
            }

            SoundType sound = this.getBlock().defaultBlockState().getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
         }

         if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }
   }
}
