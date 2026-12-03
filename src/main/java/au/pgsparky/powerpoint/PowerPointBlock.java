package au.pgsparky.powerpoint;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.lightswitch.LightSwitchRegistry;
import com.simibubi.create.foundation.block.IBE;
import au.pgsparky.block.ModelTurn;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Current;
import org.patryk3211.powergrid.electricity.info.Voltage;

import java.util.List;

public class PowerPointBlock extends HorizontalElectricBlock implements IBE<PowerPointBlockEntity>, IHaveElectricProperties,
        IPowerOutlets {
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    public static final BooleanProperty CEILING = BooleanProperty.create("ceiling");

    public static final float RESISTANCE = 0.03f;
    public static final float MAX_POWER = 8f;
    public static final int LEFT_OUTLET = 0, RIGHT_OUTLET = 1;
    public static final int SUPPLY_ACTIVE = 4, SUPPLY_NEUTRAL = 5;

    public static final double[] OUTLET_X = {10.6, 5.4};
    public static final double OUTLET_Y = 6.9, SWITCH_Y = 9.6;

    public static final double FRONT_Z = 15.0;

    private static final TerminalBoundingBox[] TERMINALS_NORTH = {
            null, null, null, null,
            new TerminalBoundingBox(Component.translatable("pgsparky.power_point.terminal.active").withStyle(ChatFormatting.RED),
                    8.7, 11.2, 14.9, 10.1, 12.5, 16.0).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.power_point.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.9, 11.2, 14.9, 7.3, 12.5, 16.0).withColor(IDecoratedTerminal.BLUE),
    };

    private static final TerminalBoundingBox[] OUTLETS_NORTH = {
            new TerminalBoundingBox(IDecoratedTerminal.SOCKET, OUTLET_X[0] - 1.6, OUTLET_Y - 1.6, 14.3,
                    OUTLET_X[0] + 1.6, OUTLET_Y + 1.5, 15.6),
            new TerminalBoundingBox(IDecoratedTerminal.SOCKET, OUTLET_X[1] - 1.6, OUTLET_Y - 1.6, 14.3,
                    OUTLET_X[1] + 1.6, OUTLET_Y + 1.5, 15.6),
    };
    private static final VoxelShape SHAPE_NORTH = box(2.75, 4.8, 14.4, 13.25, 11.2, 16.0);

    private static final TerminalBoundingBox[][] OUTLETS = new TerminalBoundingBox[8][], TERMINALS = new TerminalBoundingBox[8][];
    private static final VoxelShape[] SHAPES = new VoxelShape[8];

    static {
        for (boolean ceiling : new boolean[]{false, true})
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                ModelTurn turn = turn(facing, ceiling);
                int i = (ceiling ? 4 : 0) + facing.get2DDataValue();
                OUTLETS[i] = BlockStateTerminalCollection.each(OUTLETS_NORTH, turn::apply);
                TERMINALS[i] = BlockStateTerminalCollection.each(TERMINALS_NORTH, turn::apply);
                SHAPES[i] = turn.apply(SHAPE_NORTH);
            }
    }

    public static ModelTurn turn(Direction facing, boolean ceiling) {
        return ceiling ? new ModelTurn(90, ((int) facing.toYRot() + 180) % 360) : new ModelTurn(0, ((int) facing.toYRot() + 180) % 360);
    }

    public static ModelTurn turn(BlockState state) {
        return turn(state.getValue(HORIZONTAL_FACING), state.getValue(CEILING));
    }

    private static int index(BlockState state) {
        return (state.getValue(CEILING) ? 4 : 0) + state.getValue(HORIZONTAL_FACING).get2DDataValue();
    }

    public PowerPointBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(LEFT, false).setValue(RIGHT, false).setValue(CEILING, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> TERMINALS[index(state)], LEFT, RIGHT)
                .withShapeMapper(state -> SHAPES[index(state)])
                .build());
    }

    static TerminalBoundingBox rotated(TerminalBoundingBox terminal, Direction facing) {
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
        builder.add(LEFT, RIGHT, CEILING);
    }

    public static BooleanProperty switchOf(int outlet) {
        return outlet == LEFT_OUTLET ? LEFT : RIGHT;
    }

    public static TerminalBoundingBox outlet(BlockState state, int outlet) {
        return OUTLETS[index(state)][outlet];
    }

    public static int outletAt(BlockState state, BlockPos pos, Vec3 hit) {
        for (int outlet = 0; outlet < 2; outlet++)
            if (outlet(state, outlet).check(pos, hit))
                return outlet;
        return -1;
    }

    @Override
    public int outletIndexAt(BlockState state, BlockPos pos, Vec3 hit) {
        return outletAt(state, pos, hit);
    }

    @Override
    public TerminalBoundingBox outletBox(BlockState state, int outlet) {
        return outlet(state, outlet);
    }

    @Override
    public Direction plugFacing(BlockState state) {
        return state.getValue(CEILING) ? Direction.DOWN : state.getValue(HORIZONTAL_FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        BlockState state;
        if (face.getAxis().isHorizontal())
            state = defaultBlockState().setValue(HORIZONTAL_FACING, face);
        else if (face == Direction.DOWN)
            state = defaultBlockState().setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection()).setValue(CEILING, true);
        else
            return null;
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    private static Direction back(BlockState state) {
        return state.getValue(CEILING) ? Direction.UP : state.getValue(HORIZONTAL_FACING).getOpposite();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction back = back(state);
        return Block.canSupportCenter(level, pos.relative(back), back.getOpposite());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == back(state) && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    private static int switchAt(double x, double y) {
        if (y < 8.5 || y > 10.8)
            return -1;
        for (int outlet = 0; outlet < 2; outlet++)
            if (Math.abs(x - OUTLET_X[outlet]) < 1.2)
                return outlet;
        return -1;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND)
            return InteractionResult.PASS;
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        if (terminalAt(state, local) != null)
            return InteractionResult.PASS;

        int outlet = outletAt(state, pos, hit.getLocation());
        if (outlet >= 0) {
            if (!player.getMainHandItem().isEmpty())
                return InteractionResult.PASS;
            return PowerPointCordHandler.unplug(level, pos, outlet, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }

        Vec3 model = turn(state).undo(local).scale(16);
        int which = switchAt(model.x, model.y);
        if (which < 0)
            return InteractionResult.PASS;
        if (!level.isClientSide) {
            BooleanProperty property = switchOf(which);
            boolean on = !state.getValue(property);
            level.setBlock(pos, state.setValue(property, on), Block.UPDATE_ALL);
            withBlockEntityDo(level, pos, be -> be.setOn(which, on));
            float volume = 0.45f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
            if (volume > 0)
                level.playSound(null, pos, on ? LightSwitchRegistry.CLICK_ON.get() : LightSwitchRegistry.CLICK_OFF.get(),
                        SoundSource.BLOCKS, volume, 1.05f + level.random.nextFloat() * 0.1f);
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
        Current.max(10, player, tooltip);
    }

    @Override
    public Class<PowerPointBlockEntity> getBlockEntityClass() {
        return PowerPointBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PowerPointBlockEntity> getBlockEntityType() {
        return PowerPointRegistry.POWER_POINT_BE.get();
    }
}
