package au.pgsparky.cabling;

import au.pgsparky.config.SparkyConfig;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IDecoratedTerminal;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.AutoCordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.CordEntity;
import org.patryk3211.powergrid.electricity.wire.powercord.CordItem;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordEndpoint;
import org.patryk3211.powergrid.electricity.wire.powercord.ICordPlacementHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ConduitCords implements ICordPlacementHandler {
    private static final int MAX_RUN = 4096;
    private static boolean registered;

    private ConduitCords() {}

    public static synchronized void register() {
        if (registered)
            return;
        registered = true;
        CordItem.PLACEMENT_HANDLERS.add(new ConduitCords());
    }

    private static boolean threaded(BlockState state) {
        return state.getBlock() instanceof ConduitBlock && state.getValue(ConduitBlock.CORD);
    }

    private static boolean joined(BlockState a, Direction d, BlockState b) {
        return threaded(a) && threaded(b) && ConduitBlock.sameKind(a, b) && ConduitBlock.connects(a, d, b);
    }

    private static Set<BlockPos> run(Level level, BlockPos start, @Nullable BlockPos skip) {
        Set<BlockPos> seen = new LinkedHashSet<>();
        if (!threaded(level.getBlockState(start)))
            return seen;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && seen.size() < MAX_RUN) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (next.equals(skip) || seen.contains(next) || !level.isLoaded(next))
                    continue;
                if (joined(state, d, level.getBlockState(next))) {
                    seen.add(next.immutable());
                    queue.add(next.immutable());
                }
            }
        }
        return seen;
    }

    @Nullable
    private static ConduitBlockEntity entity(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ConduitBlockEntity be ? be : null;
    }

    @Nullable
    public static BlockPos resolveHub(Level level, BlockPos pos) {
        Set<BlockPos> run = run(level, pos, null);
        if (run.isEmpty())
            return null;
        BlockPos hub = null;
        ConduitBlockEntity own = entity(level, pos);
        if (own != null && own.hub() != null && run.contains(own.hub()) && isSelfHub(level, own.hub()))
            hub = own.hub();
        for (BlockPos p : run) {
            if (hub != null)
                break;
            if (isSelfHub(level, p))
                hub = p;
        }
        if (hub == null)
            hub = pos.immutable();
        for (BlockPos p : run) {
            ConduitBlockEntity be = entity(level, p);
            if (be != null)
                be.setHub(hub);
        }
        return hub;
    }

    static boolean isSelfHub(Level level, BlockPos pos) {
        ConduitBlockEntity be = entity(level, pos);
        return be != null && be.isHub();
    }

    static List<CordEntity> cordsOn(Level level, BlockPos hub) {
        List<CordEntity> cords = new ArrayList<>();
        ElectricBehaviour behaviour = BlockEntityBehaviour.get(level, hub, ElectricBehaviour.TYPE);
        if (behaviour == null)
            return cords;
        Set<BaseWireEntity> seen = new java.util.HashSet<>();
        for (int terminal = 0; terminal < 2; terminal++) {
            Set<BaseWireEntity> wires = behaviour.getConnections().get(new BlockWireEndpoint(hub, terminal));
            if (wires == null)
                continue;
            for (BaseWireEntity wire : wires)
                if (wire instanceof CordEntity cord && seen.add(wire))
                    cords.add(cord);
        }
        return cords;
    }

    @Nullable
    private static AutoCordEndpoint endAt(IWireEndpoint end, BlockPos hub) {
        return end instanceof AutoCordEndpoint auto && hub.equals(auto.getPosition()) ? auto : null;
    }

    static BlockPos plugBlock(Level level, AutoCordEndpoint end) {
        return BlockPos.containing(end.getExactPosition(level));
    }

    private static AutoCordEndpoint moved(AutoCordEndpoint end, BlockPos hub, Level level) {
        return new AutoCordEndpoint(hub, end.getEndpoint1().getTerminal(), end.getEndpoint2().getTerminal(),
                end.getExactPosition(level), end.getPlugFacing());
    }

    private static void moveCords(Level level, BlockPos from, BlockPos to, Set<BlockPos> lengths) {
        if (from.equals(to))
            return;
        for (CordEntity cord : cordsOn(level, from)) {
            AutoCordEndpoint e1 = endAt(cord.getEndpoint1(), from), e2 = endAt(cord.getEndpoint2(), from);
            boolean move1 = e1 != null && lengths.contains(plugBlock(level, e1));
            boolean move2 = e2 != null && lengths.contains(plugBlock(level, e2));
            if (cord instanceof ConduitLinkEntity link && (move1 || move2)
                    && link.runEnd() != null && link.deviceEnd() != null) {
                BlockPos p1 = move1 ? to : ((AutoCordEndpoint) cord.getEndpoint1()).getPosition();
                BlockPos p2 = move2 ? to : ((AutoCordEndpoint) cord.getEndpoint2()).getPosition();
                if (p1.equals(p2)) {
                    cord.discard();
                    continue;
                }
            }
            boolean moved = false;
            if (move1) {
                cord.setEndpoint1(moved(e1, to, level));
                moved = true;
            }
            if (move2) {
                cord.setEndpoint2(moved(e2, to, level));
                moved = true;
            }
            if (moved)
                cord.sendExtraData();
        }
    }

    private static final int MAX_THREAD = 256;

    public static void threadStretch(Level level, BlockPos start, Player player, ItemStack stack) {
        BlockState first = level.getBlockState(start);
        if (!(first.getBlock() instanceof ConduitBlock) || first.getValue(ConduitBlock.CORD))
            return;
        int limit = player.isCreative() ? MAX_THREAD : Math.min(stack.getCount(), MAX_THREAD);
        List<BlockPos> order = new ArrayList<>();
        Set<BlockPos> seen = new java.util.HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && order.size() < limit) {
            BlockPos pos = queue.poll();
            order.add(pos);
            BlockState here = level.getBlockState(pos);
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (seen.contains(next) || !level.isLoaded(next))
                    continue;
                BlockState nextState = level.getBlockState(next);

                if (ConduitBlock.sameKind(first, nextState) && !nextState.getValue(ConduitBlock.CORD)
                        && ConduitBlock.connects(here, d, nextState)) {
                    seen.add(next.immutable());
                    queue.add(next.immutable());
                }
            }
        }
        Item cord = stack.getItem();
        int done = 0;
        for (BlockPos pos : order)
            if (threadOne(level, pos, level.getBlockState(pos), cord))
                done++;
        if (done == 0)
            return;
        if (!player.isCreative())
            stack.shrink(done);
        float volume = 0.5f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (volume > 0)
            level.playSound(null, start, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, volume, 1.2f);
        player.displayClientMessage((done == 1 ? Component.translatable("pgsparky.conduit.message.threaded")
                : Component.translatable("pgsparky.conduit.message.threaded_many", done)).withStyle(ChatFormatting.GOLD), true);
    }

    private static boolean threadOne(Level level, BlockPos pos, BlockState state, Item cord) {
        if (!(state.getBlock() instanceof ConduitBlock) || state.getValue(ConduitBlock.CORD))
            return false;

        List<BlockPos> hubs = new ArrayList<>();
        Map<BlockPos, Set<BlockPos>> runs = new HashMap<>();
        for (Direction d : Direction.values()) {
            BlockPos next = pos.relative(d);
            BlockState nextState = level.getBlockState(next);
            if (!threaded(nextState) || !ConduitBlock.sameKind(state, nextState) || !ConduitBlock.connects(state, d, nextState))
                continue;
            BlockPos hub = resolveHub(level, next);
            if (hub != null && !hubs.contains(hub)) {
                hubs.add(hub);
                runs.put(hub, run(level, next, null));
            }
        }
        level.setBlock(pos, state.setValue(ConduitBlock.CORD, true), Block.UPDATE_ALL);
        ConduitBlockEntity be = entity(level, pos);
        if (be == null)
            return false;
        BlockPos hub = hubs.isEmpty() ? pos.immutable() : hubs.get(0);
        be.setHub(hub);

        be.setCord(new ItemStack(cord));

        be.skipGrace();

        for (int i = 1; i < hubs.size(); i++) {
            BlockPos other = hubs.get(i);
            Set<BlockPos> lengths = runs.get(other);
            moveCords(level, other, hub, lengths);
            for (BlockPos p : lengths) {
                ConduitBlockEntity member = entity(level, p);
                if (member != null)
                    member.setHub(hub);
            }
        }
        return true;
    }

    public static ItemStack lengthRemoved(Level level, BlockPos pos, BlockState state) {
        ConduitBlockEntity be = entity(level, pos);
        if (be == null)
            return ItemStack.EMPTY;
        ItemStack cord = be.cord();
        BlockPos hub = be.hub();
        if (hub == null || !isSelfHub(level, hub))
            hub = null;
        if (hub != null) {
            for (CordEntity c : cordsOn(level, hub)) {
                AutoCordEndpoint e1 = endAt(c.getEndpoint1(), hub), e2 = endAt(c.getEndpoint2(), hub);
                if ((e1 != null && plugBlock(level, e1).equals(pos)) || (e2 != null && plugBlock(level, e2).equals(pos)))
                    c.kill();
            }

            Set<BlockPos> done = new java.util.HashSet<>();
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (done.contains(next) || !joined(state, d, level.getBlockState(next)))
                    continue;
                Set<BlockPos> part = run(level, next, pos);
                done.addAll(part);
                if (part.contains(hub))
                    continue;
                BlockPos newHub = next.immutable();
                for (BlockPos p : part) {
                    ConduitBlockEntity member = entity(level, p);
                    if (member != null)
                        member.setHub(newHub);
                }
                moveCords(level, hub, newHub, part);
            }
        }
        be.setHub(null);

        be.setCord(ItemStack.EMPTY);
        return cord;
    }

    public static void unthread(Level level, BlockPos pos, BlockState state, Player player) {
        ItemStack cord = lengthRemoved(level, pos, state);

        level.setBlock(pos, state.setValue(ConduitBlock.CORD, false), Block.UPDATE_ALL);
        if (!cord.isEmpty() && !player.isCreative())
            player.getInventory().placeItemBackInInventory(cord);
        float volume = 0.5f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (volume > 0)
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, volume, 1.2f);
    }

    private static Vec3 plugPoint(BlockState state, BlockPos pos, Vec3 click) {
        Direction face = state.getValue(ConduitBlock.FACE);
        double raise = state.getBlock() instanceof ConduitBlock c ? c.raise(state) : 0;
        double surface = (ConduitBlock.PIPE_TO + 3 + raise) / 16.0;
        double[] c = {click.x - pos.getX(), click.y - pos.getY(), click.z - pos.getZ()};

        for (int i = 0; i < 3; i++)
            c[i] = Math.max(0.5 / 16, Math.min(15.5 / 16, c[i]));
        int axis = face.getAxis().ordinal();
        c[axis] = face.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? surface : 1 - surface;
        return new Vec3(pos.getX() + c[0], pos.getY() + c[1], pos.getZ() + c[2]);
    }

    public static boolean unplug(Level level, BlockPos pos, Player player, Vec3 click) {
        ConduitBlockEntity be = entity(level, pos);
        if (be == null || be.hub() == null)
            return false;
        BlockPos hub = be.hub();
        CordEntity best = null;
        boolean bestSecond = false;
        double bestDistance = Double.MAX_VALUE;
        for (CordEntity cord : cordsOn(level, hub)) {
            if (cord instanceof ConduitLinkEntity)
                continue;
            for (int end = 0; end < 2; end++) {
                AutoCordEndpoint e = endAt(end == 0 ? cord.getEndpoint1() : cord.getEndpoint2(), hub);
                if (e == null || !plugBlock(level, e).equals(pos))
                    continue;
                double distance = e.getExactPosition(level).distanceToSqr(click);
                if (distance < bestDistance) {
                    best = cord;
                    bestSecond = end == 1;
                    bestDistance = distance;
                }
            }
        }
        return best != null && best.cordDetach(player, bestSecond);
    }

    @Override
    public @NotNull InteractionResultHolder<ICordEndpoint> place(BlockState state, UseOnContext context) {
        if (!(state.getBlock() instanceof ConduitBlock))
            return InteractionResultHolder.pass(null);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!state.getValue(ConduitBlock.CORD)) {
            if (!level.isClientSide && player != null) {
                threadStretch(level, pos, player, context.getItemInHand());
                player.swing(context.getHand(), true);
            }

            return InteractionResultHolder.fail(null);
        }
        BlockPos hub;
        if (level.isClientSide) {
            ConduitBlockEntity be = entity(level, pos);
            hub = be != null && be.hub() != null ? be.hub() : pos;
        } else {
            hub = resolveHub(level, pos);
            if (hub == null)
                return InteractionResultHolder.fail(null);
        }
        Direction out = state.getValue(ConduitBlock.FACE).getOpposite();

        int active = ConduitBlock.isSwitched(state) && !context.isSecondaryUseActive() ? ConduitBlock.SWITCHED : ConduitBlock.LIVE;
        return InteractionResultHolder.success(new AutoCordEndpoint(hub, active, ConduitBlock.NEUTRAL,
                plugPoint(state, pos, context.getClickLocation()), out));
    }

    @Override
    public @Nullable ITerminalPlacement terminal(BlockState state, Level level, BlockHitResult hit) {
        if (!threaded(state))
            return null;
        Vec3 p = plugPoint(state, hit.getBlockPos(), hit.getLocation()).subtract(Vec3.atLowerCornerOf(hit.getBlockPos())).scale(16);
        return new TerminalBoundingBox(IDecoratedTerminal.CORD, p.x - 1.2, p.y - 1.2, p.z - 1.2, p.x + 1.2, p.y + 1.2, p.z + 1.2);
    }
}
