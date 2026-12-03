package au.pgsparky.led;

import au.pgsparky.strip.fixture.StripRuns;
import au.pgsparky.strip.fixture.strip.StripPart;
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
import org.jetbrains.annotations.Nullable;
import au.pgsparky.tile.CeilingTiles;
import org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;

public class LedCeilingPanelBlock extends HorizontalAxisElectricBlock
        implements IBE<LedCeilingPanelBlockEntity>, IAcceptCord, CeilingBlock, SpecialBlockItemRequirement {
    private static final TerminalBoundingBox[] TERMINALS = new TerminalBoundingBox[] {
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 3, 3, 6.5, 6, 5, 9.5),
            new TerminalBoundingBox(IDecoratedTerminal.CONNECTOR, 10, 3, 6.5, 13, 5, 9.5)
    };

    public LedCeilingPanelBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(CeilingTiles.LIGHT_TILE, false)
                .setValue(StripPart.PROPERTY, StripPart.SINGLE)
                .setValue(LedLight.PROPERTY, LedLight.OFF));
        setTerminalCollection(horizontalZTerminals(this, TERMINALS, Shapes.or(
                box(0, 0, 0, 16, 2, 16),
                box(1, 2, 1, 15, 3, 15),
                box(6.5, 3, 3, 9.5, 4.5, 13))));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(StripPart.PROPERTY, LedLight.PROPERTY, CeilingTiles.LIGHT_TILE);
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
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return CeilingTiles.removeAttachment(context, new ItemStack(LedRegistry.LED_PANEL_ITEM.get()), state);
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(LedRegistry.LED_PANEL_ITEM.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state),
                new ItemStack(LedRegistry.LED_PANEL_ITEM.get())));
    }

    @Override
    public Class<LedCeilingPanelBlockEntity> getBlockEntityClass() {
        return LedCeilingPanelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedCeilingPanelBlockEntity> getBlockEntityType() {
        return LedRegistry.LED_CEILING_PANEL_BE.get();
    }
}
