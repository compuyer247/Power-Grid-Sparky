package au.pgsparky.led;

import au.pgsparky.tile.CeilingTiles;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.wire.powercord.IAcceptCord;
import org.patryk3211.powergrid.general.ceilingtile.CeilingBlock;

import java.util.List;

public class CeilingTileLedDownlightBlock extends ElectricBlock
        implements IBE<LedFixtureBlockEntity>, IAcceptCord, CeilingBlock, SpecialBlockItemRequirement, ILedFixture {
    private static final TerminalBoundingBox[] TERMINALS = {
            new TerminalBoundingBox(Component.translatable("pgsparky.led_downlight.terminal.active").withStyle(ChatFormatting.RED),
                    9.4, 3.6, 12.2, 11.2, 4.9, 13.8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.led_downlight.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    4.8, 3.6, 12.2, 6.6, 4.9, 13.8).withColor(IDecoratedTerminal.BLUE)
    };
    private static final VoxelShape SHAPE = Shapes.or(
            box(0, 0, 0, 16, 2, 16),
            box(5.5, 2, 5.5, 10.5, 5, 10.5),
            box(4, 2, 11.5, 12, 3.6, 14.5),
            box(4.8, 3.6, 12.2, 6.6, 4.9, 13.8),
            box(9.4, 3.6, 12.2, 11.2, 4.9, 13.8));

    public CeilingTileLedDownlightBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(LedLight.PROPERTY, LedLight.OFF)
                .setValue(CeilingTiles.LIGHT_TILE, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> TERMINALS, LedLight.PROPERTY, CeilingTiles.LIGHT_TILE)
                .withShapeMapper(state -> SHAPE)
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LedLight.PROPERTY, CeilingTiles.LIGHT_TILE);
    }

    @Override
    public float ratedPower() {
        return LedDownlightBlock.RATED_POWER;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (placementHelper(state, level, pos, player, hand, hit) == InteractionResult.SUCCESS)
            return ItemInteractionResult.SUCCESS;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return CeilingTiles.removeAttachment(context, new ItemStack(LedRegistry.LED_DOWNLIGHT_ITEM.get()), state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(LedRegistry.LED_DOWNLIGHT_ITEM.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, List.of(
                CeilingTiles.tileStack(state), new ItemStack(LedRegistry.LED_DOWNLIGHT_ITEM.get())));
    }

    @Override
    public boolean renderPlug() {
        return true;
    }

    @Override
    public Class<LedFixtureBlockEntity> getBlockEntityClass() {
        return LedFixtureBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedFixtureBlockEntity> getBlockEntityType() {
        return LedRegistry.LED_FIXTURE_BE.get();
    }
}
