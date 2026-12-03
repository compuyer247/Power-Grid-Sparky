package au.pgsparky.item;

import au.pgsparky.block.FluorescentTrofferBlock;
import au.pgsparky.registry.ModBlocks;
import au.pgsparky.tile.CeilingTiles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.general.ceilingtile.CeilingTileBlock;

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

public class FluorescentLightItem extends BlockItem {
    public FluorescentLightItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockState(pos).getBlock() instanceof CeilingTileBlock) {
            Player player = context.getPlayer();
            if (player != null && !player.mayBuild())
                return InteractionResult.PASS;
            if (!level.isClientSide)
                installInTile(context, level, pos, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(context);
    }

    private static void installInTile(UseOnContext context, Level level, BlockPos pos, Player player) {
        FluorescentTrofferBlock troffer = ModBlocks.CEILING_FLUORESCENT_LIGHT.get();
        boolean sneaking = player != null && player.isShiftKeyDown();

        Direction facing = context.getHorizontalDirection();
        if (sneaking)
            facing = facing.getClockWise();
        BlockState state = CeilingTiles.fittedInto(troffer.defaultBlockState(), level.getBlockState(pos))
                .setValue(HORIZONTAL_AXIS, facing.getAxis());
        if (!sneaking)
            state = troffer.alignToNeighbours(state, level, pos);
        state = troffer.withLinks(state, level, pos);

        level.setBlockAndUpdate(pos, state);
        level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                1f, 0.9f + level.random.nextFloat() * 0.2f);
        if (player == null || !player.isCreative())
            context.getItemInHand().shrink(1);
    }
}
