package au.pgsparky.audio.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordEndpoint;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class SpeakerLine {
    public static Set<SpeakerBlockEntity> trace(Level level, BlockPos amp, int terminal) {
        Set<SpeakerBlockEntity> found = new HashSet<>();
        Set<BlockWireEndpoint> visited = new HashSet<>();
        ArrayDeque<BlockWireEndpoint> queue = new ArrayDeque<>();
        BlockWireEndpoint start = new BlockWireEndpoint(amp, terminal);
        visited.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockWireEndpoint at = queue.poll();
            if (level.getBlockEntity(at.getPos()) instanceof SpeakerBlockEntity speaker)
                found.add(speaker);

            if (level.getBlockEntity(at.getPos()) instanceof VolumeControlBlockEntity) {
                int through = at.getTerminal() == VolumeControlBlock.IN_POSITIVE ? VolumeControlBlock.OUT_POSITIVE
                        : at.getTerminal() == VolumeControlBlock.OUT_POSITIVE ? VolumeControlBlock.IN_POSITIVE : -1;
                if (through >= 0)
                    visit(new BlockWireEndpoint(at.getPos(), through), visited, queue);
            }
            ElectricBehaviour behaviour = at.getElectricBehaviour(level);
            if (behaviour == null)
                continue;
            Set<BaseWireEntity> wires = behaviour.getConnections().get(at);
            if (wires == null)
                continue;
            for (BaseWireEntity wire : wires) {
                if (wire.getEndpoint1() instanceof ICordEndpoint a && wire.getEndpoint2() instanceof ICordEndpoint b) {
                    followCord(at, a, b, visited, queue);
                    followCord(at, b, a, visited, queue);
                } else {
                    visit(wire.getEndpoint1(), visited, queue);
                    visit(wire.getEndpoint2(), visited, queue);
                }
            }
        }
        return found;
    }

    private static void followCord(BlockWireEndpoint at, ICordEndpoint from, ICordEndpoint to,
                                   Set<BlockWireEndpoint> visited, ArrayDeque<BlockWireEndpoint> queue) {
        if (at.equals(from.getEndpoint1()))
            visit(to.getEndpoint1(), visited, queue);
        if (at.equals(from.getEndpoint2()))
            visit(to.getEndpoint2(), visited, queue);
    }

    private static void visit(IWireEndpoint endpoint, Set<BlockWireEndpoint> visited, ArrayDeque<BlockWireEndpoint> queue) {
        if (endpoint instanceof BlockWireEndpoint block && visited.add(block))
            queue.add(block);
    }

    private SpeakerLine() {}
}
