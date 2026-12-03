package au.pgsparky.powerpoint;

import au.pgsparky.tile.CeilingTiles;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class HangingPowerPointItem extends BlockItem {
    public HangingPowerPointItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState tile = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (!CeilingTiles.isTile(tile) || player != null && player.isShiftKeyDown())
            return super.useOn(context);
        if (player != null && !player.mayBuild())
            return InteractionResult.PASS;
        if (!level.getBlockState(pos.below()).canBeReplaced())
            return InteractionResult.FAIL;
        if (!level.isClientSide) {
            var facing = context.getHorizontalDirection().getOpposite();
            BlockState top = CeilingTiles.fittedInto(getBlock().defaultBlockState(), tile)
                    .setValue(HangingPowerPointBlock.HORIZONTAL_FACING, facing)
                    .setValue(HangingPowerPointBlock.TILE, true)
                    .setValue(HangingPowerPointBlock.LENGTH, 1);
            level.setBlock(pos, top, Block.UPDATE_ALL);
            level.setBlock(pos.below(), PowerPointRegistry.HANGING_POWER_POINT_DROP.get().defaultBlockState()
                    .setValue(HangingPowerPointDropBlock.HORIZONTAL_FACING, facing)
                    .setValue(HangingPowerPointDropBlock.END, true), Block.UPDATE_ALL);
            level.playSound(null, pos, top.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1f, 0.9f + level.random.nextFloat() * 0.2f);
            if (player == null || !player.isCreative())
                context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
