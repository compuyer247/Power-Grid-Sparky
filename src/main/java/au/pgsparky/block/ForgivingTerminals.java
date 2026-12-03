package au.pgsparky.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public interface ForgivingTerminals extends IElectric {
    double SLACK = 1.0 / 512;

    @Override
    default int terminalIndexAt(BlockState state, Vec3 pos) {
        int exact = IElectric.super.terminalIndexAt(state, pos);
        if (exact >= 0)
            return exact;
        for (int i = 0; i < terminalCount(); i++)
            if (near(terminal(state, i), pos))
                return i;
        return -1;
    }

    @Override
    default ITerminalPlacement terminalAt(BlockState state, Vec3 pos) {
        ITerminalPlacement exact = IElectric.super.terminalAt(state, pos);
        if (exact != null)
            return exact;
        for (int i = 0; i < terminalCount(); i++) {
            ITerminalPlacement terminal = terminal(state, i);
            if (near(terminal, pos))
                return terminal;
        }
        return null;
    }

    private static boolean near(ITerminalPlacement terminal, Vec3 pos) {
        if (!(terminal instanceof TerminalBoundingBox box))
            return false;
        AABB outline = box.getOutline().inflate(SLACK);
        return pos.x >= outline.minX && pos.x <= outline.maxX
                && pos.y >= outline.minY && pos.y <= outline.maxY
                && pos.z >= outline.minZ && pos.z <= outline.maxZ;
    }
}
