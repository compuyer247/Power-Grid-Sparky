package au.pgsparky.cabling;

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
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class ConduitItem extends BlockItem {
    @Nullable
    private final Supplier<? extends Block> throughTile;
    private final Supplier<? extends Block> onTile;

    public ConduitItem(Block block, @Nullable Supplier<? extends Block> throughTile, Supplier<? extends Block> onTile,
                       Properties properties) {
        super(block, properties);
        this.throughTile = throughTile;
        this.onTile = onTile;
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
            BlockState fitted = null;
            Direction wallAbove = throughTile == null ? null : CeilingTileConduitBlock.wallAbove(level, pos);
            if (wallAbove != null && throughTile.get() instanceof ConduitBlock through)

                fitted = through.defaultBlockState().setValue(ConduitBlock.FACE, wallAbove).setValue(ConduitBlock.AXIS, Direction.Axis.Y);
            else if (onTile.get() instanceof ConduitBlock lying)

                fitted = lying.defaultBlockState().setValue(ConduitBlock.FACE, Direction.DOWN)
                        .setValue(ConduitBlock.AXIS, context.getHorizontalDirection().getAxis());
            if (fitted != null) {
                if (!level.isClientSide) {
                    fitted = CeilingTiles.fittedInto(fitted, tile);
                    fitted = ((ConduitBlock) fitted.getBlock()).withArms(fitted, level, pos);
                    level.setBlockAndUpdate(pos, fitted);
                    level.playSound(null, pos, fitted.getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                            1f, 0.9f + level.random.nextFloat() * 0.2f);
                    if (player == null || !player.isCreative())
                        context.getItemInHand().shrink(1);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return super.useOn(context);
    }
}
