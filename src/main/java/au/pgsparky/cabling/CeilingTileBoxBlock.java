package au.pgsparky.cabling;

import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;
import java.util.function.Supplier;

public class CeilingTileBoxBlock extends ConduitBoxBlock implements CeilingBlock, SpecialBlockItemRequirement {
    private static final VoxelShape TILE = Block.box(0, 0, 0, 16, 2, 16);
    private final Supplier<? extends Item> boxItem;

    public CeilingTileBoxBlock(Properties properties, boolean switched, Supplier<? extends Item> boxItem) {
        super(properties, switched);
        this.boxItem = boxItem;
        registerDefaultState(defaultBlockState().setValue(CeilingTiles.LIGHT_TILE, false).setValue(FACE, Direction.DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CeilingTiles.LIGHT_TILE);
    }

    @Override
    protected double terminalRaise() {
        return CeilingTileConduitBlock.RAISE;
    }

    @Override
    public double raise(BlockState state) {
        return CeilingTileConduitBlock.RAISE;
    }

    @Override
    protected VoxelShape makeShape(BlockState state) {
        return Shapes.or(super.makeShape(state).move(0, CeilingTileConduitBlock.RAISE / 16, 0), TILE);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return CeilingTiles.removeAttachment(context, new ItemStack(boxItem.get()), state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(boxItem.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state), new ItemStack(boxItem.get())));
    }
}
