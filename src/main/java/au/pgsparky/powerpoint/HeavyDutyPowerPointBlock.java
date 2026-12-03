package au.pgsparky.powerpoint;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.switchboard.SwitchboardRegistry;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.info.Current;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Voltage;

import java.util.List;

public class HeavyDutyPowerPointBlock extends HorizontalElectricBlock implements IBE<HeavyDutyPowerPointBlockEntity>,
        IHaveElectricProperties, IPowerOutlets {
    public static final BooleanProperty ON = BooleanProperty.create("on");
    public static final BooleanProperty PLUGGED = BooleanProperty.create("plugged");

    public static final float RATED_CURRENT = 63f;

    public static final float RESISTANCE = 0.002f;

    public static final float MAX_POWER = 26f;
    public static final int OUTLET_ACTIVE = 0, OUTLET_NEUTRAL = 1, SUPPLY_ACTIVE = 2, SUPPLY_NEUTRAL = 3;

    public static final double KNOB_X = 8, KNOB_Y = 11.0, SOCKET_X = 8, SOCKET_Y = 4.0;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            null, null,
            new TerminalBoundingBox(Component.translatable("pgsparky.heavy_duty_power_point.terminal.active").withStyle(ChatFormatting.RED),
                    9.0, 15.5, 13.6, 10.6, 16.0, 15.4).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.heavy_duty_power_point.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.4, 15.5, 13.6, 7.0, 16.0, 15.4).withColor(IDecoratedTerminal.BLUE),
    };

    private static final TerminalBoundingBox OUTLET_NORTH = new TerminalBoundingBox(IDecoratedTerminal.SOCKET,
            SOCKET_X - 3.8, SOCKET_Y - 3.8, 10.4, SOCKET_X + 3.8, SOCKET_Y + 3.8, 12.2);
    private static final TerminalBoundingBox[] OUTLETS = new TerminalBoundingBox[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL)
            OUTLETS[facing.get2DDataValue()] = PowerPointBlock.rotated(OUTLET_NORTH, facing);
    }

    private static final VoxelShape BODY = Shapes.or(
            box(4, 0.5, 13, 12, 15.5, 16),
            box(4.25, 8.25, 11.25, 11.75, 15.25, 13),
            box(4.25, 0.75, 11.25, 11.75, 7.75, 13),
            box(KNOB_X - 2.6, KNOB_Y - 2.6, 9.2, KNOB_X + 2.6, KNOB_Y + 2.6, 11.25));
    private static final VoxelShaper CLOSED = VoxelShaper.forHorizontal(Shapes.or(BODY,
            box(5.2, 0.7, 10.45, 10.8, 7.55, 11.25)), Direction.NORTH);

    private static final VoxelShaper OPEN = VoxelShaper.forHorizontal(BODY, Direction.NORTH);

    public HeavyDutyPowerPointBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(ON, false).setValue(PLUGGED, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(TERMINALS_NORTH,
                        t -> PowerPointBlock.rotated(t, state.getValue(HORIZONTAL_FACING))), ON, PLUGGED)
                .withShapeMapper(state -> (state.getValue(PLUGGED) ? OPEN : CLOSED).get(state.getValue(HORIZONTAL_FACING)))
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON, PLUGGED);
    }

    @Override
    public int outletIndexAt(BlockState state, BlockPos pos, Vec3 hit) {
        return outletBox(state, 0).check(pos, hit) ? 0 : -1;
    }

    @Override
    public TerminalBoundingBox outletBox(BlockState state, int outlet) {
        return OUTLETS[state.getValue(HORIZONTAL_FACING).get2DDataValue()];
    }

    @Override
    public Direction plugFacing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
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
        return Block.canSupportCenter(level, pos.relative(facing.getOpposite()), facing);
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

        if (outletIndexAt(state, pos, hit.getLocation()) == 0) {
            if (!player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            if (!PowerPointCordHandler.unplug(level, pos, 0, player))
                return InteractionResult.PASS;
            if (!level.isClientSide)
                withBlockEntityDo(level, pos, HeavyDutyPowerPointBlockEntity::checkPlug);
            return InteractionResult.SUCCESS;
        }

        Direction facing = state.getValue(HORIZONTAL_FACING);
        double x = switch (facing) {
            case EAST -> local.z;
            case SOUTH -> 1 - local.x;
            case WEST -> 1 - local.z;
            default -> local.x;
        } * 16;
        double y = local.y * 16;
        if (Math.abs(x - KNOB_X) > 2.7 || Math.abs(y - KNOB_Y) > 2.7)
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            boolean on = !state.getValue(ON);
            level.setBlock(pos, state.setValue(ON, on), Block.UPDATE_ALL);
            withBlockEntityDo(level, pos, be -> be.setOn(on));
            float volume = 0.6f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
            if (volume > 0)
                level.playSound(null, pos, on ? SwitchboardRegistry.MAIN_ON.get() : SwitchboardRegistry.MAIN_OFF.get(),
                        SoundSource.BLOCKS, volume * 0.6f, 1.25f + level.random.nextFloat() * 0.1f);
            player.displayClientMessage(Component.translatable("pgsparky.heavy_duty_power_point.message.switch",
                    Component.translatable(on ? "pgsparky.breaker.on" : "pgsparky.breaker.off")
                            .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED)), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public void appendProperties(ItemStack stack, Player player, List<Component> tooltip) {
        Voltage.max(250, player, tooltip);
        Current.max(RATED_CURRENT, player, tooltip);
    }

    @Override
    public Class<HeavyDutyPowerPointBlockEntity> getBlockEntityClass() {
        return HeavyDutyPowerPointBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HeavyDutyPowerPointBlockEntity> getBlockEntityType() {
        return PowerPointRegistry.HEAVY_DUTY_POWER_POINT_BE.get();
    }
}
