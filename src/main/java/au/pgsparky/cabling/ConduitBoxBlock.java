package au.pgsparky.cabling;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;

public class ConduitBoxBlock extends ConduitBlock {
    static final double BOX_MIN = 4, BOX_MAX = 12, BOX_TOP = 4.5;

    private static final TerminalBoundingBox[] ORDINARY_DOWN = {
            new TerminalBoundingBox(Component.translatable("pgsparky.conduit_box.terminal.active").withStyle(ChatFormatting.RED),
                    9.3, BOX_TOP, 7.2, 10.9, BOX_TOP + 1.5, 8.8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.conduit_box.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    5.1, BOX_TOP, 7.2, 6.7, BOX_TOP + 1.5, 8.8).withColor(IDecoratedTerminal.BLUE),
    };
    private static final TerminalBoundingBox[] SWITCHED_DOWN = {
            new TerminalBoundingBox(Component.translatable("pgsparky.conduit_box.terminal.live").withStyle(ChatFormatting.RED),
                    9.9, BOX_TOP, 7.2, 11.5, BOX_TOP + 1.5, 8.8).withColor(IDecoratedTerminal.RED),
            new TerminalBoundingBox(Component.translatable("pgsparky.conduit_box.terminal.neutral").withStyle(ChatFormatting.BLUE),
                    4.5, BOX_TOP, 7.2, 6.1, BOX_TOP + 1.5, 8.8).withColor(IDecoratedTerminal.BLUE),
            new TerminalBoundingBox(Component.translatable("pgsparky.conduit_box.terminal.switched").withStyle(ChatFormatting.GOLD),
                    7.2, BOX_TOP, 7.2, 8.8, BOX_TOP + 1.5, 8.8).withColor(0xFFAA00),
    };

    public ConduitBoxBlock(Properties properties, boolean switched) {
        super(properties, switched);
        TerminalBoundingBox[] terminals = switched ? SWITCHED_DOWN : ORDINARY_DOWN;
        setTerminalCollection(BlockStateTerminalCollection.builder(this)
                .forAllStatesExcept(state -> BlockStateTerminalCollection.each(terminals,
                                t -> onFace(t.offset(0, terminalRaise() / 16, 0), state.getValue(FACE))),
                        CORD, AXIS, PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST, PipeBlock.UP, PipeBlock.DOWN)
                .build());
    }

    @Override
    public boolean keepsLinks() {
        return true;
    }

    protected double terminalRaise() {
        return 0;
    }

    @Override
    protected boolean bendsInCorners() {
        return false;
    }

    @Override
    public boolean alwaysElectric() {
        return true;
    }

    static TerminalBoundingBox onFace(TerminalBoundingBox t, Direction face) {
        return switch (face) {
            case DOWN -> t;
            case UP -> t.rotateAroundX(180);
            case NORTH -> t.rotateAroundX(270);
            case SOUTH -> t.rotateAroundX(90);
            case EAST -> t.rotateAroundX(270).rotateAroundY(90);
            case WEST -> t.rotateAroundX(270).rotateAroundY(270);
        };
    }

    @Override
    protected VoxelShape makeShape(BlockState state) {
        Direction face = state.getValue(FACE);
        VoxelShape shape = Shapes.or(super.makeShape(state), box(face,
                across(Direction.Axis.X, face, BOX_MIN, BOX_MAX, 0, BOX_TOP),
                across(Direction.Axis.Y, face, BOX_MIN, BOX_MAX, 0, BOX_TOP),
                across(Direction.Axis.Z, face, BOX_MIN, BOX_MAX, 0, BOX_TOP)));

        for (TerminalBoundingBox t : isSwitched() ? SWITCHED_DOWN : ORDINARY_DOWN)
            shape = Shapes.or(shape, onFace(t, face).getShape());
        return shape;
    }

    @Override
    public BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
        Direction face = state.getValue(FACE);
        for (Direction d : Direction.values())
            state = state.setValue(arm(d), d.getAxis() != face.getAxis() && joins(state, d, level.getBlockState(pos.relative(d))));
        return state;
    }

    @Override
    public boolean accepts(ItemStack wireStack) {
        return true;
    }
}
