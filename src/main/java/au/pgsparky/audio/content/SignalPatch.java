package au.pgsparky.audio.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;

import java.util.Set;

public final class SignalPatch {
    @Nullable
    public static AudioSource sourceAt(Level level, BlockPos pos, int inputTerminal) {
        BlockWireEndpoint input = new BlockWireEndpoint(pos, inputTerminal);
        ElectricBehaviour behaviour = input.getElectricBehaviour(level);
        if (behaviour == null)
            return null;
        Set<BaseWireEntity> wires = behaviour.getConnections().get(input);
        if (wires == null)
            return null;
        for (BaseWireEntity wire : wires) {
            if (wire.getItem() != ModContent.AUDIO_CABLE.get())
                continue;
            IWireEndpoint other = input.equals(wire.getEndpoint1()) ? wire.getEndpoint2() : wire.getEndpoint1();
            if (other instanceof BlockWireEndpoint end
                    && level.getBlockEntity(end.getPos()) instanceof AudioSource source
                    && end.getTerminal() == source.outputTerminal())
                return source;
        }
        return null;
    }

    private SignalPatch() {}
}
