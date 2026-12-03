package au.pgsparky.audio.content;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.tile.CeilingTiles;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = GridAudio.MOD_ID)
public final class CeilingInstallHandler {
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModContent.CEILING_SPEAKER.get()))
            return;
        Level level = event.getLevel();
        BlockState tile = level.getBlockState(event.getPos());
        if (!CeilingTiles.isTile(tile) || !event.getEntity().mayBuild())
            return;

        if (!level.isClientSide) {
            BlockState speaker = CeilingTiles.fittedInto(ModContent.CEILING_TILE_SPEAKER.get().defaultBlockState(), tile);
            level.setBlockAndUpdate(event.getPos(), speaker);
            level.playSound(null, event.getPos(), SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
            if (!event.getEntity().isCreative())
                stack.shrink(1);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    private CeilingInstallHandler() {}
}
