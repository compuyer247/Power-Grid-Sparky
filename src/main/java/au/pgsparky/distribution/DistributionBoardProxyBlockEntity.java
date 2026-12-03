package au.pgsparky.distribution;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;

import java.util.List;

public class DistributionBoardProxyBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public DistributionBoardProxyBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private BlockPos mainPos() {
        BlockState state = getBlockState();
        if (!state.hasProperty(DistributionBoardBlock.SIDE))
            return null;
        return DistributionBoardBlock.mainPos(state, worldPosition);
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return new ProxyElectricBehaviour(this, this::mainPos);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(DistributionBoardBlock.TERMINAL_COUNT);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockPos main = mainPos();
        if (main == null || level == null || !(level.getBlockEntity(main) instanceof DistributionBoardBlockEntity board))
            return false;
        return board.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }
}
