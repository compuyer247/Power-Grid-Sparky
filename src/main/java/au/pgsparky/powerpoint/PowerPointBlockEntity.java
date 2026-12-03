package au.pgsparky.powerpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public class PowerPointBlockEntity extends ElectricBlockEntity {
    private SwitchedWire leftSwitch, rightSwitch;

    public PowerPointBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 0.5f, PowerPointBlock.MAX_POWER);
    }

    private boolean switchOn(int outlet) {
        BlockState state = getBlockState();
        var property = PowerPointBlock.switchOf(outlet);
        return state.hasProperty(property) && state.getValue(property);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(6);
        var active = builder.terminalNode(PowerPointBlock.SUPPLY_ACTIVE);
        var neutral = builder.terminalNode(PowerPointBlock.SUPPLY_NEUTRAL);
        leftSwitch = builder.connectSwitch(PowerPointBlock.RESISTANCE, active, builder.terminalNode(0), switchOn(PowerPointBlock.LEFT_OUTLET));
        rightSwitch = builder.connectSwitch(PowerPointBlock.RESISTANCE, active, builder.terminalNode(2), switchOn(PowerPointBlock.RIGHT_OUTLET));
        builder.connect(PowerPointBlock.RESISTANCE, neutral, builder.terminalNode(1));
        builder.connect(PowerPointBlock.RESISTANCE, neutral, builder.terminalNode(3));
    }

    @Override
    public void initialize() {
        super.initialize();
        setOn(PowerPointBlock.LEFT_OUTLET, switchOn(PowerPointBlock.LEFT_OUTLET));
        setOn(PowerPointBlock.RIGHT_OUTLET, switchOn(PowerPointBlock.RIGHT_OUTLET));
    }

    public void setOn(int outlet, boolean on) {
        SwitchedWire wire = outlet == PowerPointBlock.LEFT_OUTLET ? leftSwitch : rightSwitch;
        if (wire != null)
            wire.setState(on);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void electricalTick() {
        if (leftSwitch != null)
            applyPower(leftSwitch);
        if (rightSwitch != null)
            applyPower(rightSwitch);
    }
}
