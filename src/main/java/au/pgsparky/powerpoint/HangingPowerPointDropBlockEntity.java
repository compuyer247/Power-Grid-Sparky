package au.pgsparky.powerpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;

public class HangingPowerPointDropBlockEntity extends ElectricBlockEntity {
    public HangingPowerPointDropBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return new ProxyElectricBehaviour(this, () -> level == null ? null : HangingPowerPointDropBlock.topOf(level, worldPosition));
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
    }
}
