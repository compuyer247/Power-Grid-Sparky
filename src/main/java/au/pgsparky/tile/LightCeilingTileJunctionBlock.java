package au.pgsparky.tile;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.general.ceilingtile.junction.CeilingTileJunctionBlock;
import org.patryk3211.powergrid.general.ceilingtile.junction.CeilingTileJunctionBlockEntity;

public class LightCeilingTileJunctionBlock extends CeilingTileJunctionBlock {
    public LightCeilingTileJunctionBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return LightTileFittings.remove(context, ModdedBlocks.CORD_JUNCTION.asStack());
    }

    @Override
    public BlockEntityType<? extends CeilingTileJunctionBlockEntity> getBlockEntityType() {
        return TileRegistry.LIGHT_CEILING_TILE_JUNCTION_BE.get();
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, BlockEntity blockEntity) {
        return LightTileFittings.parts(ModdedBlocks.CORD_JUNCTION.asStack());
    }
}
