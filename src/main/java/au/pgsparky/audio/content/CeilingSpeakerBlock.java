package au.pgsparky.audio.content;

import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

public class CeilingSpeakerBlock extends ElectricBlock implements IBE<CeilingSpeakerBlockEntity>, CeilingBlock {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(3, 2, 3, 13, 7, 13));
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(IDecoratedTerminal.POSITIVE, 4, 7, 6, 7, 9, 10).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(IDecoratedTerminal.COMMON, 9, 7, 6, 12, 9, 10).withColor(IDecoratedTerminal.GRAY)
    };

    public CeilingSpeakerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CeilingTiles.LIGHT_TILE, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> TERMINALS)
                .withShapeMapper(state -> SHAPE)
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CeilingTiles.LIGHT_TILE);
    }

    @Override
    public boolean accepts(ItemStack stack) {
        return stack.is(ModContent.SPEAKER_WIRE.get());
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return CeilingTiles.removeAttachment(context, new ItemStack(ModContent.CEILING_SPEAKER.get()), state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModContent.CEILING_SPEAKER.get());
    }

    @Override
    public Class<CeilingSpeakerBlockEntity> getBlockEntityClass() {
        return CeilingSpeakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CeilingSpeakerBlockEntity> getBlockEntityType() {
        return ModContent.CEILING_SPEAKER_BE.get();
    }
}
