package au.pgsparky.breaker;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;

import java.util.List;

public class BreakerBoxProxyBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public BreakerBoxProxyBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private BlockPos mainPos() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof LargeBreakerBoxBlock box) || !state.hasProperty(LargeBreakerBoxBlock.SIDE))
            return null;
        return box.mainPos(state, worldPosition);
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return new ProxyElectricBehaviour(this, this::mainPos);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(BreakerLayout.LARGE.terminalCount());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockPos main = mainPos();
        if (main == null || level == null || !(level.getBlockEntity(main) instanceof BreakerBoxBlockEntity box))
            return false;
        return box.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }
}
