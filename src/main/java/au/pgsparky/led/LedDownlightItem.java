package au.pgsparky.led;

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

public class LedDownlightItem extends BlockItem {
    public LedDownlightItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState tile = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (CeilingTiles.isTile(tile) && (player == null || !player.isSecondaryUseActive())) {
            if (player != null && !player.mayBuild())
                return InteractionResult.PASS;
            if (!level.isClientSide) {
                BlockState fitted = CeilingTiles.fittedInto(LedRegistry.CEILING_TILE_LED_DOWNLIGHT.get().defaultBlockState(), tile);
                level.setBlockAndUpdate(pos, fitted);
                level.playSound(null, pos, fitted.getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                        1f, 0.9f + level.random.nextFloat() * 0.2f);
                if (player == null || !player.isCreative())
                    context.getItemInHand().shrink(1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(context);
    }
}
