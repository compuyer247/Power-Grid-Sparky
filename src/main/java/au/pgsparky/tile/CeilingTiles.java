package au.pgsparky.tile;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.general.ceilingtile.CeilingTileBlock;

public final class CeilingTiles {
    public static final BooleanProperty LIGHT_TILE = BooleanProperty.create("light_tile");

    private CeilingTiles() {}

    public static boolean isTile(BlockState state) {
        return state.getBlock() instanceof CeilingTileBlock;
    }

    public static boolean isLight(BlockState tile) {
        return tile.is(TileRegistry.LIGHT_CEILING_TILE.get());
    }

    public static BlockState fittedInto(BlockState fitting, BlockState tile) {
        return fitting.hasProperty(LIGHT_TILE) ? fitting.setValue(LIGHT_TILE, isLight(tile)) : fitting;
    }

    private static boolean inLight(BlockState fitting) {
        return fitting.hasProperty(LIGHT_TILE) && fitting.getValue(LIGHT_TILE);
    }

    public static BlockState emptyTile(BlockState fitting) {
        return inLight(fitting) ? TileRegistry.LIGHT_CEILING_TILE.get().defaultBlockState() : ModdedBlocks.CEILING_TILE.getDefaultState();
    }

    public static ItemStack tileStack(BlockState fitting) {
        return inLight(fitting) ? new ItemStack(TileRegistry.LIGHT_CEILING_TILE_ITEM.get()) : ModdedBlocks.CEILING_TILE.asStack();
    }

    public static InteractionResult removeAttachment(UseOnContext context, ItemStack returned, BlockState fitting) {
        var player = context.getPlayer();
        if (player != null && !player.isCreative())
            player.addItem(returned);
        var level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlockAndUpdate(context.getClickedPos(), emptyTile(fitting));
            IWrenchable.playRemoveSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }
}
