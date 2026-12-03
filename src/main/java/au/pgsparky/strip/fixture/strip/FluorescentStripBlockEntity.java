package au.pgsparky.strip.fixture.strip;

import au.pgsparky.block.LightProjector;
import au.pgsparky.block.TubeMount;
import au.pgsparky.strip.fixture.StripRunBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FluorescentStripBlockEntity extends StripRunBlockEntity {
    private final LightProjector projector = new LightProjector();

    public FluorescentStripBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        if(level != null && !level.isClientSide)
            projector.tick(this, TubeMount.of(getBlockState()).onWall() ? 0 : getPowerLevel());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level != null && !level.isClientSide)
            projector.lazyTick(this);
    }

    @Override
    public void remove() {
        if(level != null && !level.isClientSide)
            projector.remove(this);
        super.remove();
    }
}
