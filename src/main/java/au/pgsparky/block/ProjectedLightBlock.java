package au.pgsparky.block;

import au.pgsparky.config.SparkyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.light.bulb.ILightBulb;

public class ProjectedLightBlock extends Block {
    public static final BooleanProperty BRIGHT = BooleanProperty.create("bright");
    private static final int CHECK_INTERVAL = 40;

    public ProjectedLightBlock(Properties properties) {
        super(properties
                .lightLevel(state -> state.getValue(BRIGHT) ? ILightBulb.LIGHT_LEVEL_FULL_POWER : ILightBulb.LIGHT_LEVEL_LOW_POWER)
                .noCollission()
                .noLootTable()
                .noOcclusion()
                .replaceable()
                .noTerrainParticles()
                .pushReaction(PushReaction.DESTROY)
                .air());
        registerDefaultState(stateDefinition.any().setValue(BRIGHT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BRIGHT);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide)
            level.scheduleTick(pos.immutable(), this, CHECK_INTERVAL);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isFedFromAbove(level, pos))
            level.scheduleTick(pos, this, CHECK_INTERVAL + random.nextInt(20));
        else
            level.removeBlock(pos, false);
    }

    private boolean isFedFromAbove(Level level, BlockPos pos) {
        int configured = SparkyConfig.get(SparkyConfig.SERVER.projectionRange);
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i < configured * IProjectsLight.MAX_RANGE_MULTIPLIER; i++) {
            cursor.move(0, 1, 0);
            if (!level.isLoaded(cursor))
                return true;
            BlockState above = level.getBlockState(cursor);
            if (above.getBlock() instanceof IProjectsLight fixture)
                return i < fixture.projectionRange(configured) && fixture.isProjecting(above);
            if (!above.is(this) && !above.isAir())
                return false;
        }
        return false;
    }
}
