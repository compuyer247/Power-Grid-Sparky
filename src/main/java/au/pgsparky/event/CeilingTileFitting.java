package au.pgsparky.event;

import au.pgsparky.led.LedRegistry;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.strip.fixture.StripRuns;
import au.pgsparky.tile.CeilingTiles;
import au.pgsparky.tile.LightCeilingTileBlock;
import au.pgsparky.tile.TileRegistry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;
import org.patryk3211.powergrid.general.ceilingtile.CeilingTileBlock;

public final class CeilingTileFitting {
    private CeilingTileFitting() {}

    @Nullable
    private static Block tileVersionOf(ItemStack stack) {
        if(stack.is(StripRegistry.STRIP_LIGHT_ITEM.get()))
            return StripRegistry.STRIP_TROFFER.get();
        if(stack.is(LedRegistry.LED_PANEL_ITEM.get()))
            return LedRegistry.LED_CEILING_PANEL.get();
        return null;
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        var stack = event.getItemStack();
        var block = tileVersionOf(stack);
        if(block == null)
            return;
        var player = event.getEntity();
        if(player.isShiftKeyDown() || !player.mayBuild())
            return;
        var level = event.getLevel();
        var pos = event.getPos();
        var tile = level.getBlockState(pos);
        if(!(tile.getBlock() instanceof CeilingTileBlock))
            return;

        if(!level.isClientSide) {
            var axis = StripRuns.align(block, level, pos, player.getDirection().getAxis());
            var placed = StripRuns.withPart(block, CeilingTiles.fittedInto(block.defaultBlockState(), tile)
                    .setValue(HorizontalAxisElectricBlock.HORIZONTAL_AXIS, axis), level, pos);
            level.setBlockAndUpdate(pos, placed);
            level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS,
                    1.0f, 0.9f + level.random.nextFloat() * 0.2f);
            if(!player.isCreative())
                stack.shrink(1);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    @Nullable
    private static Block lightTileVersionOf(ItemStack stack) {
        if(ModdedBlocks.CORD_JUNCTION.is(stack.getItem()))
            return TileRegistry.LIGHT_CEILING_TILE_JUNCTION.get();
        if(ModdedBlocks.FACTORY_LIGHT.is(stack.getItem()))
            return TileRegistry.LIGHT_CEILING_TILE_LAMP.get();
        if(ModdedBlocks.WIRE_CONNECTOR.is(stack.getItem()))
            return TileRegistry.LIGHT_CEILING_TILE_CONNECTOR.get();
        if(ModdedBlocks.SOLAR_PANEL.is(stack.getItem()))
            return TileRegistry.LIGHT_CEILING_TILE_SOLAR.get();
        return null;
    }

    @SubscribeEvent
    public static void onFitPowerGridFitting(PlayerInteractEvent.RightClickBlock event) {
        var stack = event.getItemStack();
        var fitting = lightTileVersionOf(stack);
        if(fitting == null)
            return;
        var player = event.getEntity();
        var level = event.getLevel();
        var pos = event.getPos();

        if(!CeilingTiles.isLight(level.getBlockState(pos)) || !player.mayBuild() || player.isSecondaryUseActive())
            return;
        if(!level.isClientSide) {
            var state = fitting.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            if(stack.getItem() instanceof net.minecraft.world.item.BlockItem item)
                level.playSound(null, pos, item.getBlock().defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                        1.0f, 0.75f + level.random.nextFloat() * 0.25f);
            if(!player.isCreative())
                stack.shrink(1);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    @SubscribeEvent
    public static void onExtendLightCeiling(PlayerInteractEvent.RightClickBlock event) {
        if(event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(TileRegistry.LIGHT_CEILING_TILE_ITEM.get()))
            return;
        var level = event.getLevel();
        var state = level.getBlockState(event.getPos());
        if(!(state.getBlock() instanceof CeilingBlock))
            return;
        if(!LightCeilingTileBlock.extendCeiling(level, event.getPos(), state, event.getEntity(), event.getHand(), event.getHitVec()))
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
