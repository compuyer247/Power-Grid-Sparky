package au.pgsparky.tile;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.collections.ModdedBlocks;
import org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlock;
import org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlockEntity;

public class LightCeilingTileConnectorBlock extends CeilingTileConnectorBlock {
    public LightCeilingTileConnectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return LightTileFittings.remove(context, ModdedBlocks.WIRE_CONNECTOR.asStack());
    }

    @Override
    public BlockEntityType<? extends CeilingTileConnectorBlockEntity> getBlockEntityType() {
        return TileRegistry.LIGHT_CEILING_TILE_CONNECTOR_BE.get();
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, BlockEntity blockEntity) {
        return LightTileFittings.parts(ModdedBlocks.WIRE_CONNECTOR.asStack());
    }
}
