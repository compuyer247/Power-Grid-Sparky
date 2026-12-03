package au.pgsparky.pole;

import au.pgsparky.block.ForgivingTerminals;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class PhotocellBlock extends ElectricBlock implements IBE<PhotocellBlockEntity>, ForgivingTerminals {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public static final BooleanProperty DARK = BooleanProperty.create("dark");
    public static final int IN = 0, OUT = 1;
    public static final float RESISTANCE = 0.05f;

    public static final float MAX_POWER = 15f;

    private static final TerminalBoundingBox[] TERMINALS_UP = {
            new TerminalBoundingBox(Component.translatable("pgsparky.photocell.terminal.in").withStyle(ChatFormatting.RED),
                    11.0, 0, 6.9, 12.8, 1.6, 9.1).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.photocell.terminal.out").withStyle(ChatFormatting.GOLD),
                    3.2, 0, 6.9, 5.0, 1.6, 9.1).withColor(IDecoratedTerminal.RED),
    };
    private static final TerminalBoundingBox[] TERMINALS_WALL_NORTH = {
            new TerminalBoundingBox(Component.translatable("pgsparky.photocell.terminal.in").withStyle(ChatFormatting.RED),
                    11.0, 3.5, 5.6, 12.8, 5.1, 7.8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.photocell.terminal.out").withStyle(ChatFormatting.GOLD),
                    3.2, 3.5, 5.6, 5.0, 5.1, 7.8).withColor(IDecoratedTerminal.RED),
    };

    private static final VoxelShape SHAPE_UP = Shapes.or(box(5, 0, 5, 11, 1.2, 11), box(5.5, 1.2, 5.5, 10.5, 6.2, 10.5));
    private static final VoxelShaper SHAPE_WALL = VoxelShaper.forHorizontal(Shapes.or(
            box(7, 2, 9, 9, 3.5, 16), box(5, 3.5, 3.5, 11, 4.7, 9.5), box(5.5, 4.7, 4, 10.5, 9.7, 9)), Direction.NORTH);

    public PhotocellBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(DARK, false));
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStates(state -> {
                    Direction facing = state.getValue(FACING);
                    if (facing == Direction.UP || facing == Direction.DOWN)
                        return TERMINALS_UP;
                    return BlockStateTerminalCollection.each(TERMINALS_WALL_NORTH, t -> switch (facing) {
                        case SOUTH -> t.rotateAroundY(180);
                        case EAST -> t.rotateAroundY(90);
                        case WEST -> t.rotateAroundY(270);
                        default -> t;
                    });
                })
                .withShapeMapper(state -> {
                    Direction facing = state.getValue(FACING);
                    return facing.getAxis().isVertical() ? SHAPE_UP : SHAPE_WALL.get(facing);
                })
                .build());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, DARK);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        if (face == Direction.DOWN)
            return null;
        BlockState state = defaultBlockState().setValue(FACING, face);
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).isAir();
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }

    @Override
    public Class<PhotocellBlockEntity> getBlockEntityClass() {
        return PhotocellBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PhotocellBlockEntity> getBlockEntityType() {
        return PoleRegistry.PHOTOCELL_BE.get();
    }
}
