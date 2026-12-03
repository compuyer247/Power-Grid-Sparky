package au.pgsparky.powerpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public class HeavyDutyPowerPointBlockEntity extends ElectricBlockEntity {
    private SwitchedWire activePole, neutralPole;

    public HeavyDutyPowerPointBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(10);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 1.0f, HeavyDutyPowerPointBlock.MAX_POWER);
    }

    private boolean switchedOn() {
        BlockState state = getBlockState();
        return state.hasProperty(HeavyDutyPowerPointBlock.ON) && state.getValue(HeavyDutyPowerPointBlock.ON);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        boolean on = switchedOn();
        activePole = builder.connectSwitch(HeavyDutyPowerPointBlock.RESISTANCE,
                builder.terminalNode(HeavyDutyPowerPointBlock.SUPPLY_ACTIVE), builder.terminalNode(HeavyDutyPowerPointBlock.OUTLET_ACTIVE), on);
        neutralPole = builder.connectSwitch(HeavyDutyPowerPointBlock.RESISTANCE,
                builder.terminalNode(HeavyDutyPowerPointBlock.SUPPLY_NEUTRAL), builder.terminalNode(HeavyDutyPowerPointBlock.OUTLET_NEUTRAL), on);
    }

    @Override
    public void initialize() {
        super.initialize();
        setOn(switchedOn());
    }

    public void setOn(boolean on) {
        if (activePole != null)
            activePole.setState(on);
        if (neutralPole != null)
            neutralPole.setState(on);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void electricalTick() {
        if (activePole != null)
            applyPower(activePole);
        if (neutralPole != null)
            applyPower(neutralPole);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        checkPlug();
    }

    public void checkPlug() {
        if (level == null || level.isClientSide)
            return;
        BlockState state = getBlockState();
        if (!state.hasProperty(HeavyDutyPowerPointBlock.PLUGGED))
            return;
        boolean plugged = PowerPointCordHandler.pluggedIn(level, worldPosition, 0) != null;
        if (state.getValue(HeavyDutyPowerPointBlock.PLUGGED) != plugged)
            level.setBlock(worldPosition, state.setValue(HeavyDutyPowerPointBlock.PLUGGED, plugged), Block.UPDATE_ALL);
    }
}
