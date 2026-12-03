package au.pgsparky.lightswitch;

import au.pgsparky.config.SparkyConfig;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Resistance;
import org.patryk3211.powergrid.electricity.info.Voltage;

import java.util.List;

public class LightSwitchBlock extends HorizontalElectricBlock implements IBE<LightSwitchBlockEntity>, IHaveElectricProperties {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;

    public static final float RESISTANCE = 0.05f;

    public static final int IN = 0, OUT = 1, NEUTRAL_IN = 2, NEUTRAL_OUT = 3;

    public static final float NEUTRAL_RESISTANCE = 0.01f;
    public static final float FLASHOVER_VOLTAGE = 320f;
    public static final float MAX_POWER = 13f;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.light_switch.terminal.in").withStyle(ChatFormatting.RED),
                    5.9, 13.0, 14.9, 7.3, 14.3, 16.0).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.light_switch.terminal.out").withStyle(ChatFormatting.GOLD),
                    8.7, 13.0, 14.9, 10.1, 14.3, 16.0).withColor(IDecoratedTerminal.RED),

            null, null
    };
    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontal(box(4.8, 3.0, 14.4, 11.2, 13.0, 16.0), Direction.NORTH);

    public LightSwitchBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(ON, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(TERMINALS_NORTH,
                        t -> rotated(t, state.getValue(HORIZONTAL_FACING))), ON)
                .withShapeMapper(state -> SHAPE.get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    private static TerminalBoundingBox rotated(TerminalBoundingBox terminal, Direction facing) {
        return switch (facing) {
            case SOUTH -> terminal.rotateAroundY(180);
            case EAST -> terminal.rotateAroundY(90);
            case WEST -> terminal.rotateAroundY(270);
            default -> terminal;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        if (!face.getAxis().isHorizontal())
            return null;
        BlockState state = defaultBlockState().setValue(HORIZONTAL_FACING, face);
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return Block.canSupportCenter(level, wall, facing);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(HORIZONTAL_FACING).getOpposite() && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return InteractionResult.PASS;
        boolean on = !state.getValue(ON);
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(ON, on), Block.UPDATE_ALL);
            withBlockEntityDo(level, pos, be -> be.setOn(on));
            float volume = 0.45f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
            if (volume > 0)
                level.playSound(null, pos, on ? LightSwitchRegistry.CLICK_ON.get() : LightSwitchRegistry.CLICK_OFF.get(),
                        SoundSource.BLOCKS, volume, 0.95f + level.random.nextFloat() * 0.1f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public void appendProperties(ItemStack stack, Player player, List<Component> tooltip) {
        Resistance.series(RESISTANCE, player, tooltip);
        Voltage.max(250, player, tooltip);
    }

    @Override
    public Class<LightSwitchBlockEntity> getBlockEntityClass() {
        return LightSwitchBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LightSwitchBlockEntity> getBlockEntityType() {
        return LightSwitchRegistry.LIGHT_SWITCH_BE.get();
    }
}
