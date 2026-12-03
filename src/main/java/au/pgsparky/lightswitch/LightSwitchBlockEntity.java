package au.pgsparky.lightswitch;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public class LightSwitchBlockEntity extends ElectricBlockEntity {
    private SwitchedWire wire;
    private boolean welded;
    private boolean flashEffect;

    public LightSwitchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 0.5f, LightSwitchBlock.MAX_POWER);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        BlockState state = getBlockState();
        boolean on = state.hasProperty(LightSwitchBlock.ON) && state.getValue(LightSwitchBlock.ON);
        wire = builder.connectSwitch(LightSwitchBlock.RESISTANCE, builder.terminalNode(LightSwitchBlock.IN),
                builder.terminalNode(LightSwitchBlock.OUT), on);

        builder.connect(LightSwitchBlock.NEUTRAL_RESISTANCE, builder.terminalNode(LightSwitchBlock.NEUTRAL_IN),
                builder.terminalNode(LightSwitchBlock.NEUTRAL_OUT));
    }

    @Override
    public void initialize() {
        super.initialize();
        BlockState state = getBlockState();
        if (wire != null)
            wire.setState(welded || (state.hasProperty(LightSwitchBlock.ON) && state.getValue(LightSwitchBlock.ON)));
    }

    public void setOn(boolean on) {
        if (wire != null)
            wire.setState(on || welded);
    }

    @Override
    public boolean isNoisy() {
        return false;
    }

    @Override
    public void electricalTick() {
        if (wire == null)
            return;
        applyPower(wire);
        if (!welded && !wire.getState() && wire.isConverged()
                && Math.abs(wire.potentialDifference()) > LightSwitchBlock.FLASHOVER_VOLTAGE) {
            welded = true;
            wire.setState(true);
            flashEffect = true;
            if (level instanceof ServerLevel server) {
                var c = worldPosition.getCenter();
                Direction out = getBlockState().getValue(LightSwitchBlock.HORIZONTAL_FACING);
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x + out.getStepX() * 0.45, c.y, c.z + out.getStepZ() * 0.45,
                        12, 0.1, 0.1, 0.1, 0.15);
                server.sendParticles(ParticleTypes.SMOKE, c.x + out.getStepX() * 0.45, c.y, c.z + out.getStepZ() * 0.45,
                        3, 0.05, 0.05, 0.05, 0.01);
                float volume = 0.5f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
                if (volume > 0)
                    level.playSound(null, worldPosition, ModSounds.BURNOUT.get(), SoundSource.BLOCKS, volume, 0.8f);
            }
            setChanged();
        }
    }

    public boolean isWelded() {
        return welded;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (welded)
            tag.putBoolean("Welded", true);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        welded = tag.getBoolean("Welded");
    }
}
