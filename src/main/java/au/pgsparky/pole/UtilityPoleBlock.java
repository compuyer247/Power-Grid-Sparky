package au.pgsparky.pole;

import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class UtilityPoleBlock extends ElectricBlock implements IBE<UtilityPoleBlockEntity>, ForgivingTerminals {
    public static final EnumProperty<PoleCrossarm> CROSSARM = EnumProperty.create("crossarm", PoleCrossarm.class);

    public static final int TERMINAL_COUNT = 2;

    public static final double POST_MIN = 5, POST_MAX = 11;

    public static final double ARM_Y0 = 7.5, ARM_Y1 = 11.5, ARM_Z0 = 5.75, ARM_Z1 = 10.25;

    public static final double[] SMALL_INSULATOR_X = {13.8, 2.2};

    private static final TerminalBoundingBox[] SMALL_ALONG_X = new TerminalBoundingBox[TERMINAL_COUNT];
    private static final TerminalBoundingBox[] SMALL_ALONG_Z = new TerminalBoundingBox[TERMINAL_COUNT];

    private static final TerminalBoundingBox[] NO_TERMINALS = new TerminalBoundingBox[TERMINAL_COUNT];

    static {
        String[] names = {"a", "b"};
        for (int i = 0; i < TERMINAL_COUNT; i++) {
            double x = SMALL_INSULATOR_X[i];
            SMALL_ALONG_X[i] = new TerminalBoundingBox(
                    Component.translatable("pgsparky.utility_pole.terminal." + names[i]).withStyle(ChatFormatting.GOLD),
                    Math.max(0.2, x - 1.8), ARM_Y1, ARM_Z0 - 0.3, Math.min(15.8, x + 1.8), 16, ARM_Z1 + 0.3)
                    .withColor(IDecoratedTerminal.GRAY);
            SMALL_ALONG_Z[i] = SMALL_ALONG_X[i].rotateAroundY(90);
            NO_TERMINALS[i] = new TerminalBoundingBox(Component.empty(), 8, 4, 8, 8, 4, 8, 0);
        }
    }

    private static final VoxelShape POST = box(POST_MIN, 0, POST_MIN, POST_MAX, 16, POST_MAX);
    private static final VoxelShaper WITH_ARM = VoxelShaper.forHorizontal(Shapes.or(POST,
            box(0, ARM_Y0, ARM_Z0, 16, ARM_Y1, ARM_Z1)), Direction.NORTH);

    private final PoleWood wood;

    public UtilityPoleBlock(PoleWood wood, Properties properties) {
        super(properties);
        this.wood = wood;
        registerDefaultState(defaultBlockState().setValue(CROSSARM, PoleCrossarm.NONE));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> {
                    PoleCrossarm arm = state.getValue(CROSSARM);
                    if (!arm.small())
                        return NO_TERMINALS;
                    return armAxis(arm) == Direction.Axis.X ? SMALL_ALONG_X : SMALL_ALONG_Z;
                })
                .withShapeMapper(state -> {
                    Direction side = state.getValue(CROSSARM).side();
                    return side == null ? POST : WITH_ARM.get(side);
                })
                .build());
    }

    public PoleWood wood() {
        return wood;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CROSSARM);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        net.minecraft.world.phys.shapes.CollisionContext context) {
        return POST;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        PoleCrossarm arm = state.getValue(CROSSARM);
        Direction side = arm.side();
        return side == null ? state : state.setValue(CROSSARM, arm.withSide(rotation.rotate(side)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        PoleCrossarm arm = state.getValue(CROSSARM);
        Direction side = arm.side();
        return side == null ? state : state.setValue(CROSSARM, arm.withSide(mirror.mirror(side)));
    }

    public static Direction.Axis armAxis(PoleCrossarm arm) {
        Direction side = arm.side();
        return side == null || side.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
    }

    public static boolean hasArmAlong(BlockState state, Direction.Axis axis) {
        return state.getBlock() instanceof UtilityPoleBlock && state.getValue(CROSSARM).big()
                && armAxis(state.getValue(CROSSARM)) == axis;
    }

    public enum Fit { FITTED, HAS_ONE, NO_ROOM }

    public static Fit fitCrossarm(Level level, BlockPos pos, BlockState state, Direction side, boolean small) {
        if (state.getValue(CROSSARM).present())
            return Fit.HAS_ONE;

        PoleCrossarm arm = PoleCrossarm.on(side.getAxis() == Direction.Axis.Z ? Direction.NORTH : Direction.EAST, small);
        if (small) {
            level.setBlock(pos, state.setValue(CROSSARM, arm), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 1.0f);
            return Fit.FITTED;
        }
        Direction out = Direction.fromAxisAndDirection(armAxis(arm), Direction.AxisDirection.POSITIVE);
        for (Direction d : new Direction[]{out, out.getOpposite()}) {
            BlockState there = level.getBlockState(pos.relative(d));
            if (!there.canBeReplaced())
                return Fit.NO_ROOM;
        }
        level.setBlock(pos, state.setValue(CROSSARM, arm), Block.UPDATE_ALL);
        PoleWood wood = state.getBlock() instanceof UtilityPoleBlock p ? p.wood() : PoleWood.OAK;
        BlockState end = PoleRegistry.CROSSARM_END.get().defaultBlockState().setValue(CrossarmEndBlock.WOOD, wood);
        for (Direction d : new Direction[]{out, out.getOpposite()})
            level.setBlock(pos.relative(d), end.setValue(CrossarmEndBlock.HORIZONTAL_FACING, d), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        return Fit.FITTED;
    }

    public static void removeCrossarm(Level level, BlockPos pos, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UtilityPoleBlock) || !state.getValue(CROSSARM).present())
            return;
        boolean small = state.getValue(CROSSARM).small();
        level.setBlock(pos, state.setValue(CROSSARM, PoleCrossarm.NONE), Block.UPDATE_ALL);

        level.removeBlockEntity(pos);
        ItemStack arm = new ItemStack(small ? PoleRegistry.SMALL_CROSSARM.get() : PoleRegistry.CROSSARM.get());
        if (player != null) {
            if (!player.isCreative())
                player.getInventory().placeItemBackInInventory(arm);
        } else {
            Block.popResource(level, pos, arm);
        }
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1f, 0.9f);
    }

    public static void checkBlockEntity(Level level, BlockPos pos, BlockState state) {
        PoleCrossarm arm = state.getValue(CROSSARM);
        if (arm.small())
            return;
        Direction side = arm.side();
        if (side != null) {
            level.setBlock(pos, state.setValue(CROSSARM, PoleCrossarm.on(side, true)), Block.UPDATE_ALL);
            return;
        }
        level.removeBlockEntity(pos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!state.getValue(CROSSARM).present())
            return InteractionResult.PASS;
        if (!context.getLevel().isClientSide)
            removeCrossarm(context.getLevel(), context.getClickedPos(), context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CROSSARM).small() ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<UtilityPoleBlockEntity> getBlockEntityClass() {
        return UtilityPoleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends UtilityPoleBlockEntity> getBlockEntityType() {
        return PoleRegistry.UTILITY_POLE_BE.get();
    }
}
