package au.pgsparky.cabling;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;

public class ConduitLinkEntity extends CordEntity {
    static final float RESISTANCE = 0.01f;

    public ConduitLinkEntity(EntityType<? extends ConduitLinkEntity> type, Level level) {
        super(type, level);
    }

    public static ConduitLinkEntity create(Level level, AutoCordEndpoint run, AutoCordEndpoint device, Item cord) {
        ConduitLinkEntity link = new ConduitLinkEntity(CablingRegistry.CONDUIT_LINK.get(), level);

        link.setItem(cord, 0);
        link.resistanceOverride = RESISTANCE;
        link.setEndpoint1(run);
        link.setEndpoint2(device);
        link.placedLength = (float) run.getExactPosition(level).distanceTo(device.getExactPosition(level)) + 0.05f;
        link.refreshTerminalPositions();
        link.setXRot(0);
        link.setOldPosAndRot();
        link.reapplyPosition();
        return link;
    }

    @Nullable
    public AutoCordEndpoint deviceEnd() {
        return endpoint2 instanceof AutoCordEndpoint auto ? auto : null;
    }

    @Nullable
    public AutoCordEndpoint runEnd() {
        return endpoint1 instanceof AutoCordEndpoint auto ? auto : null;
    }

    public boolean goesTo(BlockPos device) {
        AutoCordEndpoint end = deviceEnd();
        return end != null && device.equals(end.getPosition());
    }

    @Nullable
    public int[] devicePair() {
        AutoCordEndpoint end = deviceEnd();
        return end == null ? null : new int[]{end.getEndpoint1().getTerminal(), end.getEndpoint2().getTerminal()};
    }

    @Nullable
    public int[] runPair() {
        AutoCordEndpoint end = runEnd();
        return end == null ? null : new int[]{end.getEndpoint1().getTerminal(), end.getEndpoint2().getTerminal()};
    }

    @Override
    public void updateCurveParams() {
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected boolean testForOverheat(float temperature, float energy) {
        return false;
    }

    @Override
    public boolean isOverheated() {
        return false;
    }
}
