package au.pgsparky.powerpoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

public class HangingPowerPointBlockEntity extends ElectricBlockEntity {
    private static final double NEON_ON = 70, NEON_OFF = 55;

    private SwitchedWire switchWire;
    private FloatingNode socketActive, socketNeutral;

    public HangingPowerPointBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 0.5f, PowerPointBlock.MAX_POWER);
    }

    private boolean switchOn() {
        BlockState state = getBlockState();
        return state.hasProperty(HangingPowerPointBlock.ON) && state.getValue(HangingPowerPointBlock.ON);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        socketActive = builder.terminalNode(0);
        socketNeutral = builder.terminalNode(1);
        switchWire = builder.connectSwitch(PowerPointBlock.RESISTANCE, builder.terminalNode(HangingPowerPointBlock.SUPPLY_ACTIVE),
                socketActive, switchOn());
        builder.connect(PowerPointBlock.RESISTANCE, builder.terminalNode(HangingPowerPointBlock.SUPPLY_NEUTRAL), socketNeutral);
    }

    @Override
    public void initialize() {
        super.initialize();
        setOn(switchOn());
    }

    public void setOn(boolean on) {
        if (switchWire != null)
            switchWire.setState(on);
    }

    public double socketVolts() {
        return socketActive == null ? 0 : Math.abs(socketActive.getVoltage() - socketNeutral.getVoltage());
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void electricalTick() {
        if (switchWire == null || level == null)
            return;
        applyPower(switchWire);
        BlockState state = getBlockState();
        if (!state.hasProperty(HangingPowerPointBlock.LIT))
            return;
        boolean lit = state.getValue(HangingPowerPointBlock.LIT);
        double volts = switchWire.getState() ? socketVolts() : 0;
        boolean now = lit ? volts > NEON_OFF : volts > NEON_ON;
        if (now != lit) {
            BlockState shown = state.setValue(HangingPowerPointBlock.LIT, now);
            level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
            HangingPowerPointBlock.showOnBox(level, worldPosition, shown);
        }
    }
}
