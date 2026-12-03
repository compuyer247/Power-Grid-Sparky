package au.pgsparky.block;

import au.pgsparky.registry.ModItems;
import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;

public class FluorescentTrofferBlock extends FluorescentFixtureBlock implements CeilingBlock, SpecialBlockItemRequirement {
    private static final TerminalBoundingBox[] TERMINALS_Z = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 3, 9, 6.5, 6, 11, 9.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 10, 9, 6.5, 13, 11, 9.5)
    };
    private static final TerminalBoundingBox[] TERMINALS_X =
            BlockStateTerminalCollection.each(TERMINALS_Z, terminal -> terminal.rotateAroundY(90));

    public FluorescentTrofferBlock(Properties properties) {
        super(properties);

        registerDefaultState(defaultBlockState().setValue(CeilingTiles.LIGHT_TILE, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> state.getValue(HORIZONTAL_AXIS) == Direction.Axis.Z ? TERMINALS_Z : TERMINALS_X,
                        LINK_NEG, LINK_POS, LAMP_A, LAMP_B, CeilingTiles.LIGHT_TILE)
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CeilingTiles.LIGHT_TILE);
    }

    @Override
    protected VoxelShape createShape(Direction.Axis axis, boolean linkNeg, boolean linkPos) {
        double start = linkNeg ? 0 : 0.5;
        double end = linkPos ? 16 : 15.5;

        VoxelShape body = Shapes.or(
                box(0, 0, 0, 16, 2, 16),
                box(1.5, 2, start, 14.5, 9, end));
        return axis == Direction.Axis.Z ? body : FluorescentBattenBlock.rotateToX(body);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (placementHelper(state, level, pos, player, hand, hit) == InteractionResult.SUCCESS)
            return ItemInteractionResult.SUCCESS;
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide)
            withBlockEntityDo(context.getLevel(), context.getClickedPos(), be -> be.ejectTube(context.getPlayer()));
        return CeilingTiles.removeAttachment(context, new ItemStack(ModItems.FLUORESCENT_LIGHT.get()), state);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state),
                new ItemStack(ModItems.FLUORESCENT_LIGHT.get())));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.FLUORESCENT_LIGHT.get());
    }
}
