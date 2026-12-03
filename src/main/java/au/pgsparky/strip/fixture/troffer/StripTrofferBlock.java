package au.pgsparky.strip.fixture.troffer;

import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.block.LampState;
import au.pgsparky.strip.fixture.StripLamp;
import au.pgsparky.strip.fixture.StripRuns;
import au.pgsparky.strip.fixture.strip.StripPart;
import org.jetbrains.annotations.Nullable;
import au.pgsparky.tile.CeilingTiles;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;

public class StripTrofferBlock extends HorizontalAxisElectricBlock
        implements IBE<StripTrofferBlockEntity>, IAcceptCord, CeilingBlock, SpecialBlockItemRequirement {
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 5, 7, 2, 8, 9, 5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 8, 7, 11, 11, 9, 14)
    };

    public StripTrofferBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(StripLamp.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(CeilingTiles.LIGHT_TILE, false)
                .setValue(StripPart.PROPERTY, StripPart.SINGLE)
                .setValue(StripLamp.PROPERTY, LampState.EMPTY));
        setTerminalCollection(horizontalZTerminals(this, TERMINALS, Shapes.or(
                box(0, 0, 0, 16, 2, 16),
                box(3, 2, 1, 13, 7, 15))));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(StripPart.PROPERTY, StripLamp.PROPERTY, CeilingTiles.LIGHT_TILE);
    }

    public BlockState withPart(BlockState state, BlockGetter level, BlockPos pos) {
        return StripRuns.withPart(this, state, level, pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if(direction.getAxis() == state.getValue(HORIZONTAL_AXIS))
            return withPart(state, level, pos);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState updateAfterWrenched(BlockState newState, UseOnContext context) {
        return withPart(newState, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if(placementHelper(state, level, pos, player, hand, hit) == InteractionResult.SUCCESS)
            return ItemInteractionResult.SUCCESS;
        if(hand != InteractionHand.MAIN_HAND)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var be = getBlockEntity(level, pos);
        if(be == null)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return be.useTube(player, hand, stack);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(!player.getItemInHand(hand).isEmpty())
            return InteractionResult.PASS;
        var be = getBlockEntity(level, pos);
        if(be == null)
            return InteractionResult.PASS;
        return be.removeTube(player, hand) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if(!context.getLevel().isClientSide)
            withBlockEntityDo(context.getLevel(), context.getClickedPos(), be -> be.ejectTubes(context.getPlayer()));
        return CeilingTiles.removeAttachment(context, new ItemStack(StripRegistry.STRIP_LIGHT_ITEM.get()), state);
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(StripRegistry.STRIP_LIGHT_ITEM.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state),
                new ItemStack(StripRegistry.STRIP_LIGHT_ITEM.get())));
    }

    @Override
    public Class<StripTrofferBlockEntity> getBlockEntityClass() {
        return StripTrofferBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends StripTrofferBlockEntity> getBlockEntityType() {
        return StripRegistry.STRIP_TROFFER_BE.get();
    }
}
