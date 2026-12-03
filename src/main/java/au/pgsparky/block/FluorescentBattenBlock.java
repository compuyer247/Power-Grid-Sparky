package au.pgsparky.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;

public class FluorescentBattenBlock extends FluorescentFixtureBlock implements IAcceptConnector, IProjectsLight {
    public FluorescentBattenBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TubeMount.PROPERTY, TubeMount.CEILING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TubeMount.PROPERTY);
    }

    @Override
    protected VoxelShape createShape(Direction.Axis axis, boolean linkNeg, boolean linkPos) {
        double start = linkNeg ? 0 : 0.5;
        double end = linkPos ? 16 : 15.5;

        VoxelShape body = Shapes.or(
                box(0.5, 13.5, start, 15.5, 16, end),
                box(4, 11, start, 12, 13.5, end));
        return axis == Direction.Axis.Z ? body : rotateToX(body);
    }

    static VoxelShape rotateToX(VoxelShape shape) {
        VoxelShape[] result = {Shapes.empty()};
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                result[0] = Shapes.or(result[0], Shapes.box(z1, y1, x1, z2, y2, x2)));
        return result[0];
    }

    @Override
    public boolean isProjecting(BlockState state) {
        return !TubeMount.of(state).onWall() && (lamp(state, 0).isLit() || lamp(state, 1).isLit());
    }

    @Override
    public boolean renderPlug() {
        return true;
    }
}
