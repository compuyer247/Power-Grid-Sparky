package au.pgsparky.tile;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

public final class LightTileFittings {
    private LightTileFittings() {}

    public static InteractionResult remove(UseOnContext context, ItemStack fitting) {
        var player = context.getPlayer();
        if (player != null && !player.isCreative())
            player.addItem(fitting);
        var level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlockAndUpdate(context.getClickedPos(), TileRegistry.LIGHT_CEILING_TILE.get().defaultBlockState());
            IWrenchable.playRemoveSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }

    public static ItemRequirement parts(ItemStack fitting) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME,
                List.of(new ItemStack(TileRegistry.LIGHT_CEILING_TILE_ITEM.get()), fitting));
    }
}
