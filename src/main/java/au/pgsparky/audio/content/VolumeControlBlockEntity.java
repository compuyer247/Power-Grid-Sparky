package au.pgsparky.audio.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;

public class VolumeControlBlockEntity extends ElectricBlockEntity {
    private static final double OFF_RATIO = 1000;

    private static final float WINDING_OHMS = 0.5f;

    private int builtLevel;

    public VolumeControlBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int level() {
        BlockState state = getBlockState();
        return state.hasProperty(VolumeControlBlock.LEVEL) ? state.getValue(VolumeControlBlock.LEVEL) : VolumeControlBlock.MAX_LEVEL;
    }

    public double gain() {
        return VolumeControlBlock.gain(level());
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        builtLevel = level();
        double g = VolumeControlBlock.gain(builtLevel);
        float ratio = (float) (g > 0 ? 1 / g : OFF_RATIO);
        builder.couple(ratio, WINDING_OHMS * ratio * ratio,
                builder.terminalNode(VolumeControlBlock.OUT_POSITIVE), builder.terminalNode(VolumeControlBlock.OUT_COMMON),
                builder.terminalNode(VolumeControlBlock.IN_POSITIVE), builder.terminalNode(VolumeControlBlock.IN_COMMON));
    }

    @Override
    public void initialize() {
        super.initialize();
        rebuildIfNeeded();
    }

    void rebuildIfNeeded() {
        if (electricBehaviour != null && builtLevel != level())
            electricBehaviour.rebuildCircuit(false);
    }
}
