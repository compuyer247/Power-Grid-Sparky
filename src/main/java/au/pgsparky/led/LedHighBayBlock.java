package au.pgsparky.led;

import au.pgsparky.block.IProjectsLight;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.deviceconnector.IAcceptConnector;

public class LedHighBayBlock extends ElectricBlock implements IBE<LedFixtureBlockEntity>, IAcceptConnector, IProjectsLight, ILedFixture {
    public static final float RATED_POWER = 60f;
    private static final VoxelShape SHAPE = Shapes.or(
            box(1, 1.5, 1, 15, 9.5, 15),
            box(5.4, 9.5, 5.4, 10.6, 13.4, 10.6),
            box(7.5, 13.4, 7.5, 8.5, 16, 8.5));

    public LedHighBayBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LedLight.PROPERTY).lightLevel()));
        registerDefaultState(defaultBlockState().setValue(LedLight.PROPERTY, LedLight.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LedLight.PROPERTY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public float ratedPower() {
        return RATED_POWER;
    }

    @Override
    public boolean isProjecting(BlockState state) {
        return state.getValue(LedLight.PROPERTY).isLit();
    }

    @Override
    public int projectionRange(int configured) {
        return configured * 2;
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
