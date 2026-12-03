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

public class MainShutoffProxyBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public MainShutoffProxyBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private BlockPos mainPos() {
        BlockState state = getBlockState();
        if (!state.hasProperty(MainShutoffBlock.HALF))
            return null;
        return MainShutoffBlock.mainPos(state, worldPosition);
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        return new ProxyElectricBehaviour(this, this::mainPos);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(MainShutoffBlock.TERMINAL_COUNT);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockPos main = mainPos();
        if (main == null || level == null || !(level.getBlockEntity(main) instanceof MainShutoffBlockEntity box))
            return false;
        return box.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }
}
