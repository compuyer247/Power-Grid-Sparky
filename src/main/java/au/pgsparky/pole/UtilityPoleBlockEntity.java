package au.pgsparky.pole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectric;

public class UtilityPoleBlockEntity extends ElectricBlockEntity {
    private boolean checked;

    public UtilityPoleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        if (checked || level == null || level.isClientSide)
            return;
        checked = true;
        if (getBlockState().getBlock() instanceof UtilityPoleBlock)
            UtilityPoleBlock.checkBlockEntity(level, worldPosition, getBlockState());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(getBlockState().getBlock() instanceof IElectric electric ? electric.terminalCount() : 2);
    }
}
