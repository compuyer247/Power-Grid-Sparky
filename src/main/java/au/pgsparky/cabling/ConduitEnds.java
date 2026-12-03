package au.pgsparky.cabling;

import au.pgsparky.lightswitch.LightSwitchBlock;
import au.pgsparky.powerpoint.HeavyDutyPowerPointBlock;
import au.pgsparky.powerpoint.PowerPointBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.socket.SocketBlock;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ConduitEnds {
    static final int GRACE_TICKS = 40;
    static final int CHECK_EVERY = 10;

    private static final int[] LIVE_NEUTRAL = {ConduitBlock.LIVE, ConduitBlock.NEUTRAL};
    private static final int[] LIVE_SWITCHED = {ConduitBlock.LIVE, ConduitBlock.SWITCHED};
    private static final int[] SWITCHED_NEUTRAL = {ConduitBlock.SWITCHED, ConduitBlock.NEUTRAL};

    private static final int[] SOCKET_TERMINALS = {0, 1};
    private static final int[] SWITCH_LOOP = {LightSwitchBlock.IN, LightSwitchBlock.OUT};

    private ConduitEnds() {}

    public static boolean isDevice(BlockState state) {
        Block block = state.getBlock();
        return block instanceof PowerPointBlock || block instanceof HeavyDutyPowerPointBlock || block instanceof LightSwitchBlock
                || block instanceof SocketBlock;
    }

    @Nullable
    private static BlockPos hubOf(ConduitLinkEntity link) {
        AutoCordEndpoint run = link.runEnd();
        return run == null ? null : run.getPosition();
    }

    @Nullable
    private static BlockPos lengthOf(Level level, ConduitLinkEntity link) {
        AutoCordEndpoint run = link.runEnd();
        return run == null ? null : ConduitCords.plugBlock(level, run);
    }

    private static List<ConduitLinkEntity> linksAt(Level level, BlockPos hub, BlockPos length) {
        List<ConduitLinkEntity> links = new ArrayList<>();
        for (CordEntity cord : ConduitCords.cordsOn(level, hub))
            if (cord instanceof ConduitLinkEntity link && hub.equals(hubOf(link)) && length.equals(lengthOf(level, link)))
                links.add(link);
        return links;
    }

    private static Set<ConduitLinkEntity> linksInto(Level level, BlockPos device, int... terminals) {
        Set<ConduitLinkEntity> links = new LinkedHashSet<>();
        ElectricBehaviour behaviour = BlockEntityBehaviour.get(level, device, ElectricBehaviour.TYPE);
        if (behaviour == null)
            return links;
        for (int terminal : terminals) {
            Set<BaseWireEntity> wires = behaviour.getConnections().get(new BlockWireEndpoint(device, terminal));
            if (wires != null)
                for (BaseWireEntity wire : wires)
                    if (wire instanceof ConduitLinkEntity link && link.isAlive())
                        links.add(link);
        }
        return links;
    }

    private static boolean takenElsewhere(Level level, ConduitLinkEntity other, BlockPos hub, BlockPos length,
                                          @Nullable ConduitLinkEntity existing) {
        if (other == existing || !hub.equals(hubOf(other)))
            return false;
        BlockPos otherLength = lengthOf(level, other);
        if (length.equals(otherLength))
            return false;
        return existing == null || otherLength == null || otherLength.asLong() < length.asLong();
    }

    private record Want(int[] run, BlockPos target, int[] terminals) {
        boolean matches(ConduitLinkEntity link) {
            return link.goesTo(target) && Arrays.equals(run, link.runPair()) && Arrays.equals(terminals, link.devicePair());
        }
    }

    @Nullable
    private static Want intoDevice(Level level, BlockPos device, BlockState deviceState, BlockPos hub, BlockPos length,
                                   boolean switched, @Nullable ConduitLinkEntity existing) {
        if (deviceState.getBlock() instanceof PowerPointBlock) {
            for (ConduitLinkEntity other : linksInto(level, device, PowerPointBlock.SUPPLY_ACTIVE))
                if (takenElsewhere(level, other, hub, length, existing))
                    return null;
            return new Want(LIVE_NEUTRAL, device, new int[]{PowerPointBlock.SUPPLY_ACTIVE, PowerPointBlock.SUPPLY_NEUTRAL});
        }
        if (deviceState.getBlock() instanceof HeavyDutyPowerPointBlock) {
            for (ConduitLinkEntity other : linksInto(level, device, HeavyDutyPowerPointBlock.SUPPLY_ACTIVE))
                if (takenElsewhere(level, other, hub, length, existing))
                    return null;
            return new Want(LIVE_NEUTRAL, device,
                    new int[]{HeavyDutyPowerPointBlock.SUPPLY_ACTIVE, HeavyDutyPowerPointBlock.SUPPLY_NEUTRAL});
        }
        if (deviceState.getBlock() instanceof SocketBlock) {
            for (ConduitLinkEntity other : linksInto(level, device, SOCKET_TERMINALS[0]))
                if (takenElsewhere(level, other, hub, length, existing))
                    return null;
            return new Want(switched ? SWITCHED_NEUTRAL : LIVE_NEUTRAL, device, SOCKET_TERMINALS);
        }
        if (!(deviceState.getBlock() instanceof LightSwitchBlock))
            return null;

        Set<ConduitLinkEntity> others = linksInto(level, device, LightSwitchBlock.IN, LightSwitchBlock.OUT);
        for (ConduitLinkEntity other : others)
            if (takenElsewhere(level, other, hub, length, existing))
                return null;
        if (switched)

            return new Want(LIVE_SWITCHED, device, SWITCH_LOOP);

        BlockPos in = null, out = null;
        for (ConduitLinkEntity other : others) {
            int[] pair = other.devicePair();
            if (other == existing || hub.equals(hubOf(other)) || pair == null || Arrays.equals(pair, SWITCH_LOOP))
                continue;
            if (pair[0] == LightSwitchBlock.OUT)
                out = hubOf(other);
            else
                in = hubOf(other);
        }
        int[] inSide = {LightSwitchBlock.IN, LightSwitchBlock.NEUTRAL_IN};
        int[] outSide = {LightSwitchBlock.OUT, LightSwitchBlock.NEUTRAL_OUT};
        if (existing != null) {
            int[] pair = existing.devicePair();
            if (pair != null && pair[0] == LightSwitchBlock.IN && in == null)
                return new Want(LIVE_NEUTRAL, device, inSide);
            if (pair != null && pair[0] == LightSwitchBlock.OUT && out == null)
                return new Want(LIVE_NEUTRAL, device, outSide);
        }
        if (in == null)
            return new Want(LIVE_NEUTRAL, device, inSide);
        if (out == null)
            return new Want(LIVE_NEUTRAL, device, outSide);
        return null;
    }

    @Nullable
    private static Want tieTo(Level level, BlockPos hub, BlockPos length, BlockPos otherHub, @Nullable ConduitLinkEntity existing) {
        for (CordEntity cord : ConduitCords.cordsOn(level, hub))
            if (cord instanceof ConduitLinkEntity other && other.goesTo(otherHub) && takenElsewhere(level, other, hub, length, existing))
                return null;
        return new Want(LIVE_NEUTRAL, otherHub, LIVE_NEUTRAL);
    }

    static void update(ConduitBlockEntity be) {
        Level level = be.getLevel();
        if (level == null || level.isClientSide)
            return;
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof ConduitBlock conduit) || !state.getValue(ConduitBlock.CORD))
            return;
        BlockPos pos = be.getBlockPos();
        Direction face = state.getValue(ConduitBlock.FACE);
        boolean switched = conduit.isSwitched();
        List<Direction> fitted = ConduitEndBlock.fittedSides(state);

        List<Direction> ties = new ArrayList<>(2);
        if (switched)
            for (Direction d : Direction.values()) {
                if (d.getAxis() == face.getAxis())
                    continue;
                BlockState other = level.getBlockState(pos.relative(d));
                if (other.getBlock() instanceof ConduitBlock c && !c.isSwitched() && other.getValue(ConduitBlock.CORD)
                        && other.getValue(ConduitBlock.FACE) == face)
                    ties.add(d);
            }
        boolean box = conduit instanceof ConduitBoxBlock;
        if (fitted.isEmpty() && ties.isEmpty() && !box)
            return;

        BlockPos hub = be.hub();
        if (hub != null && !level.isLoaded(hub))

            return;
        if (hub == null || !ConduitCords.isSelfHub(level, hub))
            hub = ConduitCords.resolveHub(level, pos);
        if (hub == null || BlockEntityBehaviour.get(level, hub, ElectricBehaviour.TYPE) == null)
            return;

        List<ConduitLinkEntity> mine = linksAt(level, hub, pos);
        List<ConduitLinkEntity> keep = new ArrayList<>();
        List<BlockPos> tiedHubs = new ArrayList<>();
        Item cord = cordItem(be, level, hub);

        for (Direction side : fitted) {
            BlockPos device = pos.relative(side);
            BlockState deviceState = level.getBlockState(device);
            if (!isDevice(deviceState))
                continue;
            ConduitLinkEntity existing = find(mine, keep, device);
            Want want = intoDevice(level, device, deviceState, hub, pos, switched, existing);
            make(level, want, mine, keep, hub, pos, face, side, cord);
        }
        for (Direction side : ties) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next))
                continue;
            BlockPos otherHub = ConduitCords.resolveHub(level, next);
            if (otherHub == null || tiedHubs.contains(otherHub) || BlockEntityBehaviour.get(level, otherHub, ElectricBehaviour.TYPE) == null)
                continue;
            tiedHubs.add(otherHub);
            ConduitLinkEntity existing = find(mine, keep, otherHub);
            Want want = tieTo(level, hub, pos, otherHub, existing);
            make(level, want, mine, keep, hub, pos, face, side, cord);
        }
        if (box && !hub.equals(pos)) {
            Direction along = alongSurface(face);
            make(level, new Want(LIVE_NEUTRAL, pos, LIVE_NEUTRAL), mine, keep, hub, pos, face, along, cord);
            if (switched)
                make(level, new Want(SWITCHED_NEUTRAL, pos, SWITCHED_NEUTRAL), mine, keep, hub, pos, face, along, cord);
        }

        for (ConduitLinkEntity link : mine)
            if (!keep.contains(link))
                link.discard();
    }

    @Nullable
    private static ConduitLinkEntity find(List<ConduitLinkEntity> mine, List<ConduitLinkEntity> keep, BlockPos target) {
        for (ConduitLinkEntity link : mine)
            if (link.goesTo(target) && !keep.contains(link))
                return link;
        return null;
    }

    private static void make(Level level, @Nullable Want want, List<ConduitLinkEntity> mine, List<ConduitLinkEntity> keep,
                             BlockPos hub, BlockPos length, Direction face, Direction side, @Nullable Item cord) {
        if (want == null)
            return;
        for (ConduitLinkEntity link : mine)
            if (!keep.contains(link) && want.matches(link)) {
                keep.add(link);
                return;
            }
        ConduitLinkEntity link = spawn(level, hub, length, face, side, want, cord);
        if (link != null)
            keep.add(link);
    }

    private static Direction alongSurface(Direction face) {
        return face.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    @Nullable
    private static Item cordItem(ConduitBlockEntity be, Level level, BlockPos hub) {
        if (!be.cord().isEmpty())
            return be.cord().getItem();
        if (level.getBlockEntity(hub) instanceof ConduitBlockEntity hubBe && !hubBe.cord().isEmpty())
            return hubBe.cord().getItem();
        return null;
    }

    private static Vec3 point(BlockPos pos, Direction face, Direction side, double along) {
        double toSurface = 0.5 - (ConduitBlock.PIPE_FROM + ConduitBlock.PIPE_TO) / 2 / 16;
        return Vec3.atCenterOf(pos)
                .add(side.getStepX() * along, side.getStepY() * along, side.getStepZ() * along)
                .add(face.getStepX() * toSurface, face.getStepY() * toSurface, face.getStepZ() * toSurface);
    }

    @Nullable
    private static ConduitLinkEntity spawn(Level level, BlockPos hub, BlockPos length, Direction face, Direction side,
                                           Want want, @Nullable Item cord) {
        if (cord == null)
            return null;

        boolean inside = want.target().equals(length);
        AutoCordEndpoint run = new AutoCordEndpoint(hub, want.run()[0], want.run()[1],
                point(length, face, side, inside ? -0.1 : 0.3), null);
        AutoCordEndpoint into = new AutoCordEndpoint(want.target(), want.terminals()[0], want.terminals()[1],
                point(length, face, side, inside ? 0.1 : 0.7), null);
        if (!run.isValid(level) || !into.isValid(level))
            return null;
        var runNode = run.getEndpoint1().getNode(level);
        if (runNode == null || runNode == into.getEndpoint1().getNode(level))
            return null;
        ConduitLinkEntity link;
        try {
            link = ConduitLinkEntity.create(level, run, into, cord);
        } catch (RuntimeException e) {
            return null;
        }
        if (!level.addFreshEntity(link)) {
            link.discard();
            return null;
        }
        return link;
    }
}
