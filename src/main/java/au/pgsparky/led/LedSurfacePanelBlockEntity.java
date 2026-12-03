package au.pgsparky.led;

import au.pgsparky.block.LightProjector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class LedSurfacePanelBlockEntity extends LedPanelBlockEntity {
    private final LightProjector projector = new LightProjector();

    public LedSurfacePanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        if(level != null && !level.isClientSide)
            projector.tick(this, getPowerLevel());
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
