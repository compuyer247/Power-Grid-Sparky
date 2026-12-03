package au.pgsparky.strip.fixture.troffer;

import au.pgsparky.strip.fixture.StripRunBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class StripTrofferBlockEntity extends StripRunBlockEntity {
    public StripTrofferBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
}
