package au.pgsparky.audio.content;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public class PaMicBlock extends RackUnitBlock implements IBE<PaMicBlockEntity> {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 5, 13), Block.box(7, 5, 7, 9, 13, 9));
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4, 1, 11, 6, 4, 13).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.NEGATIVE, 7, 1, 11, 9, 4, 13).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(IDecoratedTerminal.OUTPUT, 10, 1, 11, 12, 4, 13).withColor(IDecoratedTerminal.GREEN)
    };

    public PaMicBlock(Properties properties) {
        super(properties, SHAPE, TERMINALS);
    }

    @Override
    protected boolean isSignalTerminal(int terminal) {
        return terminal == PaMicBlockEntity.OUTPUT;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
            withBlockEntityDo(level, pos, be -> serverPlayer.displayClientMessage(be.toggle(serverPlayer), true));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<PaMicBlockEntity> getBlockEntityClass() {
        return PaMicBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PaMicBlockEntity> getBlockEntityType() {
        return ModContent.PA_MIC_BE.get();
    }
}
