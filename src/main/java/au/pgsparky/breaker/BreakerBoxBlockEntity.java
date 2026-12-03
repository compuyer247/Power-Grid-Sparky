package au.pgsparky.breaker;

import au.pgsparky.config.SparkyConfig;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BreakerBoxBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private static final int LAYOUT = 1;
    private static final float MAIN_RESISTANCE = 0.002f;
    private static final float BREAKER_RESISTANCE = 0.005f;
    private static final float NEUTRAL_RESISTANCE = 0.005f;
    private static final float BLEED_RESISTANCE = 200_000f;

    private FloatingNode supplyActive, supplyNeutral, bus;
    private SwitchedWire mainSwitch;
    private SwitchedWire[] breakers;
    private SwitchedWire[] rcdActive, rcdNeutral, rcdTest;
    private FloatingNode[] rowActive, rowNeutral;

    private int builtRcdMask;

    private boolean mainOff;
    private int[] ratings;
    private int rcdMask;
    private int onMask;
    private int trippedMask;
    private float[] heat;

    private float supplyVolts;
    private float[] amps;
    private float[] leakMilliamps;
    private float[] rowVolts;

    private int syncTimer;
    private float[] sentAmps;
    private float sentSupply;
    private float[] sentRowVolts;
    private int[] leakTicks;
    private int[] testTimer;

    protected List<ItemStack> legacyDrops;

    private float[] toggle, prevToggle;
    private float mainToggle, prevMainToggle;
    private boolean animInit;

    public BreakerBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public BreakerLayout layout() {
        return getBlockState().getBlock() instanceof BreakerBoxBlock box ? box.layout() : BreakerLayout.SMALL;
    }

    public int ways() {
        return layout().ways();
    }

    protected int[] rowFirst() {
        return layout().rowFirst();
    }

    public final int rcdHole() {
        return ways();
    }

    public final int slots() {
        return ways() + 1;
    }

    public int rowOf(int slot) {
        return BreakerLayout.rowOf(slot, ways(), rowFirst());
    }

    private void buildRow(CircuitBuilder builder, int row, FloatingNode bus, FloatingNode neutral) {
        if (row == BreakerSections.V240) {
            rowActive[row] = bus;
            rowNeutral[row] = neutral;
            return;
        }
        FloatingNode active = builder.addInternalNode(), back = builder.addInternalNode();
        boolean lights = row == BreakerSections.V120;

        builder.couple(lights ? BreakerSections.RATIO_120 : BreakerSections.RATIO_12,
                lights ? BreakerSections.WINDING_120 : BreakerSections.WINDING_12, active, back, bus, neutral);
        rowActive[row] = active;
        rowNeutral[row] = back;
    }

    private float[] rowVolts() {
        if (rowVolts == null)
            rowVolts = new float[BreakerSections.COUNT];
        return rowVolts;
    }

    public float rowVolts(int row) {
        return rowVolts()[row];
    }

    private int[] ratings() {
        if (ratings == null || ratings.length != slots())
            ratings = new int[slots()];
        return ratings;
    }

    private float[] heat() {
        if (heat == null || heat.length != slots())
            heat = new float[slots()];
        return heat;
    }

    private float[] amps() {
        if (amps == null || amps.length != slots())
            amps = new float[slots()];
        return amps;
    }

    private float[] leak() {
        if (leakMilliamps == null || leakMilliamps.length != slots())
            leakMilliamps = new float[slots()];
        return leakMilliamps;
    }

    private int[] leakTicks() {
        if (leakTicks == null || leakTicks.length != slots())
            leakTicks = new int[slots()];
        return leakTicks;
    }

    private int[] testTimer() {
        if (testTimer == null || testTimer.length != slots())
            testTimer = new int[slots()];
        return testTimer;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        AABB box = new AABB(worldPosition);
        BlockState state = getBlockState();
        if (state.getBlock() instanceof LargeBreakerBoxBlock && state.hasProperty(LargeBreakerBoxBlock.HORIZONTAL_FACING)) {
            Direction right = LargeBreakerBoxBlock.rightOf(state.getValue(LargeBreakerBoxBlock.HORIZONTAL_FACING));
            box = box.expandTowards(right.getStepX(), 0, right.getStepZ());
        }
        return box;
    }

    public boolean hasBreaker(int way) {
        return way >= 0 && way < slots() && ratings()[way] > 0;
    }

    public boolean hasRcd(int way) {
        return way >= 0 && way < slots() && (rcdMask & (1 << way)) != 0;
    }

    public boolean isOccupied(int way) {
        return hasBreaker(way) || hasRcd(way);
    }

    public int rating(int way) {
        return hasBreaker(way) ? ratings()[way] : 0;
    }

    public boolean isOn(int way) {
        return isOccupied(way) && (onMask & (1 << way)) != 0;
    }

    public boolean isTripped(int way) {
        return isOccupied(way) && (trippedMask & (1 << way)) != 0;
    }

    public boolean mainOn() {
        return !mainOff;
    }

    public float amps(int way) {
        return way >= 0 && way < slots() ? amps()[way] : 0;
    }

    public int protectingRcd(int way) {
        if (way >= ways())
            return -1;
        if (rowOf(way) == BreakerSections.V240)
            return hasRcd(rcdHole()) ? rcdHole() : -1;
        for (int w = way - 1; w >= 0 && rowOf(w) == rowOf(way); w--)
            if (hasRcd(w))
                return w;
        return -1;
    }

    protected int[] protectedWays(int rcd) {
        if (rcd == rcdHole())
            return new int[]{rowFirst()[BreakerSections.V240], rowFirst()[BreakerSections.V12] - 1};
        int last = rcd;
        for (int w = rcd + 1; w < ways() && rowOf(w) == rowOf(rcd) && !hasRcd(w); w++)
            last = w;
        return new int[]{rcd + 1, last};
    }

    private boolean closed(int way) {
        if (ratings == null || way >= ratings.length || ratings[way] <= 0)
            return false;
        return (onMask & (1 << way)) != 0 && (trippedMask & (1 << way)) == 0;
    }

    private boolean rcdClosed(int way) {
        return (rcdMask & (1 << way)) != 0 && (onMask & (1 << way)) != 0 && (trippedMask & (1 << way)) == 0;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        int ways = ways(), slots = slots();
        builder.setTerminalCount(2 + 2 * ways);
        supplyActive = builder.terminalNode(0);
        supplyNeutral = builder.terminalNode(1);
        bus = builder.addInternalNode();
        mainSwitch = builder.connectSwitch(MAIN_RESISTANCE, supplyActive, bus, !mainOff);

        builder.connect(BLEED_RESISTANCE, bus, supplyNeutral);
        breakers = new SwitchedWire[slots];
        rcdActive = new SwitchedWire[slots];
        rcdNeutral = new SwitchedWire[slots];
        rcdTest = new SwitchedWire[slots];
        rowActive = new FloatingNode[BreakerSections.COUNT];
        rowNeutral = new FloatingNode[BreakerSections.COUNT];
        builtRcdMask = rcdMask & ((1 << slots) - 1);

        FloatingNode feed = null, back = null;
        int row = -1;
        for (int way = 0; way < ways; way++) {
            if (rowOf(way) != row) {
                row = rowOf(way);
                buildRow(builder, row, bus, supplyNeutral);
                feed = rowActive[row];
                back = rowNeutral[row];
                if (row == BreakerSections.V240 && (builtRcdMask & (1 << ways)) != 0) {
                    FloatingNode[] through = buildRcd(builder, ways, row);
                    feed = through[0];
                    back = through[1];
                }
            }
            if ((builtRcdMask & (1 << way)) != 0) {
                FloatingNode[] through = buildRcd(builder, way, row);
                feed = through[0];
                back = through[1];
                continue;
            }
            breakers[way] = builder.connectSwitch(BREAKER_RESISTANCE, feed,
                    builder.terminalNode(BreakerLayout.activeTerminal(way)), closed(way));
            builder.connect(NEUTRAL_RESISTANCE, back, builder.terminalNode(BreakerLayout.neutralTerminal(way)));
        }
    }

    private FloatingNode[] buildRcd(CircuitBuilder builder, int slot, int row) {
        FloatingNode out = builder.addInternalNode(), in = builder.addInternalNode();
        boolean on = rcdClosed(slot);
        rcdActive[slot] = builder.connectSwitch(Rcd.RESISTANCE, rowActive[row], out, on);
        rcdNeutral[slot] = builder.connectSwitch(Rcd.RESISTANCE, in, rowNeutral[row], on);
        rcdTest[slot] = builder.connectSwitch(Rcd.TEST_RESISTANCE, out, rowNeutral[row], false);
        return new FloatingNode[]{out, in};
    }

    @Override
    public void initialize() {
        super.initialize();
        rebuildIfNeeded();
        applySwitches();
    }

    private void rebuildIfNeeded() {
        if (electricBehaviour != null && builtRcdMask != (rcdMask & ((1 << slots()) - 1)))
            electricBehaviour.rebuildCircuit(false);
    }

    private void applySwitches() {
        if (mainSwitch != null)
            mainSwitch.setState(!mainOff);
        if (breakers == null)
            return;
        for (int way = 0; way < breakers.length; way++) {
            if (breakers[way] != null)
                breakers[way].setState(closed(way));
            if (rcdActive != null && rcdActive[way] != null) {
                boolean on = rcdClosed(way);
                rcdActive[way].setState(on);
                rcdNeutral[way].setState(on);
                rcdTest[way].setState(on && testTimer()[way] > 0);
            }
        }
    }

    private MutableComponent message(String key, int slot, Object... more) {
        if (slot == rcdHole())
            return Component.translatable("pgsparky.breaker.message." + key + ".hole", more);
        Object[] args = new Object[more.length + 1];
        args[0] = slot + 1;
        System.arraycopy(more, 0, args, 1, more.length);
        return Component.translatable("pgsparky.breaker.message." + key, args);
    }

    public MutableComponent emptyMessage(int slot) {
        return message("empty", slot).withStyle(ChatFormatting.GRAY);
    }

    private boolean wayFree(int way, Player player) {
        if (way < 0 || way >= slots())
            return false;
        if (isOccupied(way)) {
            player.displayClientMessage(message("occupied", way)
                    .withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        return true;
    }

    public boolean install(int way, ItemStack stack, Player player) {
        if (way == rcdHole()) {
            player.displayClientMessage(Component.translatable("pgsparky.breaker.message.rcd_only")
                    .withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        if (!wayFree(way, player))
            return false;
        int rating = CircuitBreakerItem.rating(stack);
        ratings()[way] = rating;
        onMask &= ~(1 << way);
        trippedMask &= ~(1 << way);
        heat()[way] = 0;
        if (!player.isCreative())
            stack.shrink(1);
        player.displayClientMessage(Component.translatable("pgsparky.breaker.message.installed",
                BreakerRatings.amps(rating).withStyle(ChatFormatting.GOLD), way + 1), true);
        play(BreakerRegistry.CLIP.get(), 0.6f, 1.0f, way);
        changed();
        return true;
    }

    public boolean installRcd(int way, ItemStack stack, Player player) {
        if (way >= 0 && way < ways() && rowOf(way) == BreakerSections.V240)
            way = rcdHole();
        if (!wayFree(way, player))
            return false;
        rcdMask |= 1 << way;
        onMask &= ~(1 << way);
        trippedMask &= ~(1 << way);
        leakTicks()[way] = 0;
        if (!player.isCreative())
            stack.shrink(1);
        int[] covers = protectedWays(way);
        player.displayClientMessage(covers[1] < covers[0] ? message("rcd_installed_none", way)
                : covers[0] == covers[1] ? message("rcd_installed_one", way, covers[0] + 1)
                : message("rcd_installed", way, covers[0] + 1, covers[1] + 1), true);
        play(BreakerRegistry.CLIP.get(), 0.6f, 0.95f, way);
        rewired();
        return true;
    }

    public void takeOut(int way, Player player) {
        if (!isOccupied(way))
            return;
        boolean rcd = hasRcd(way);
        float load = isOn(way) && mainOn() ? amps()[way] : 0;
        ItemStack item = rcd ? new ItemStack(BreakerRegistry.RCD.get()) : CircuitBreakerItem.of(ratings()[way]);
        ratings()[way] = 0;
        rcdMask &= ~(1 << way);
        onMask &= ~(1 << way);
        trippedMask &= ~(1 << way);
        amps()[way] = 0;
        leak()[way] = 0;
        if (!player.isCreative() || !player.getInventory().contains(item))
            player.getInventory().placeItemBackInInventory(item);
        play(BreakerRegistry.CLIP.get(), 0.6f, 0.8f, way);

        if (load > 1f)
            sparks(wayPoint(way), load);
        if (rcd)
            rewired();
        else
            changed();
    }

    public void flick(int way, Player player) {
        if (!isOccupied(way))
            return;
        boolean on = !isOn(way) || isTripped(way);
        if (on)
            onMask |= 1 << way;
        else
            onMask &= ~(1 << way);
        trippedMask &= ~(1 << way);
        heat()[way] = 0;
        leakTicks()[way] = 0;
        float load = amps()[way];
        if (hasRcd(way))
            player.displayClientMessage(message("rcd", way, onOff(on)), true);
        else
            player.displayClientMessage(Component.translatable("pgsparky.breaker.message.way", way + 1,
                    BreakerRatings.amps(ratings()[way]), onOff(on)), true);
        play(on ? BreakerRegistry.ON.get() : BreakerRegistry.OFF.get(), 0.5f, hasRcd(way) ? 0.9f : 1.0f, way);
        if (!on && load > 20f)
            sparks(wayPoint(way), load * 0.5f);
        changed();
    }

    public void testRcd(int way, Player player) {
        if (!hasRcd(way))
            return;
        play(BreakerRegistry.CLIP.get(), 0.35f, 1.6f, way);
        if (!isOn(way) || isTripped(way)) {
            player.displayClientMessage(message("rcd_test_off", way)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!mainOn() || supplyVolts < 20f) {
            player.displayClientMessage(message("rcd_test_dead", way)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        testTimer()[way] = Rcd.TEST_TICKS;
        applySwitches();
    }

    public void cycleRating(int way, boolean back, Player player) {
        if (hasRcd(way)) {
            player.displayClientMessage(Component.translatable("pgsparky.breaker.message.rcd_fixed")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!hasBreaker(way))
            return;
        int rating = BreakerRatings.next(ratings()[way], back);
        ratings()[way] = rating;
        heat()[way] = 0;
        player.displayClientMessage(Component.translatable("pgsparky.breaker.message.rating_way", way + 1,
                BreakerRatings.amps(rating).withStyle(ChatFormatting.GOLD)), true);
        play(BreakerRegistry.CLIP.get(), 0.35f, 1.3f, way);
        changed();
    }

    public void toggleMain(Player player) {
        mainOff = !mainOff;
        float load = totalAmps();
        player.displayClientMessage(Component.translatable("pgsparky.breaker.message.main", onOff(mainOn())), true);
        play(mainOn() ? BreakerRegistry.ON.get() : BreakerRegistry.OFF.get(), 0.7f, 0.75f, -1);
        if (!mainOn() && load > 20f)
            sparks(mainPoint(), load * 0.5f);
        changed();
    }

    public List<ItemStack> takeAllBreakers() {
        List<ItemStack> list = new ArrayList<>();
        int[] r = ratings();
        for (int way = 0; way < r.length; way++) {
            if (r[way] > 0)
                list.add(CircuitBreakerItem.of(r[way]));
            if (hasRcd(way))
                list.add(new ItemStack(BreakerRegistry.RCD.get()));
            r[way] = 0;
        }
        rcdMask = 0;
        onMask = 0;
        trippedMask = 0;
        return list;
    }

    private void changed() {
        applySwitches();
        setChanged();
        sendData();
    }

    private void rewired() {
        rebuildIfNeeded();
        changed();
    }

    private static MutableComponent onOff(boolean on) {
        return Component.translatable(on ? "pgsparky.breaker.on" : "pgsparky.breaker.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    @Override
    public void electricalTick() {
        if (breakers == null)
            return;
        float[] a = amps();
        float[] h = heat();
        float[] l = leak();
        for (int way = 0; way < breakers.length; way++) {
            if (rcdActive != null && rcdActive[way] != null) {
                rcdTick(way);
                continue;
            }
            var breaker = breakers[way];
            if (breaker == null || !breaker.getState()) {
                a[way] = 0;
                l[way] = 0;
                h[way] = BreakerTrip.cool(h[way]);
                continue;
            }
            if (!breaker.isConverged())
                continue;
            float current = (float) Math.abs(breaker.current());
            a[way] = current;
            h[way] = BreakerTrip.step(h[way], current, ratings()[way]);
            if (BreakerTrip.isShort(current, ratings()[way])) {
                int slot = way;

                ShortCircuits.seen(level, bus.getNetwork(), voltsLeft(way), ratings()[way], () -> {
                    if (breakers[slot] != null && breakers[slot].getState())
                        trip(slot);
                });
            } else if (BreakerTrip.trips(h[way])) {
                trip(way);
            }
        }
        float[] v = rowVolts();
        for (int row = 0; row < v.length; row++)
            v[row] = (float) Math.abs(rowActive[row].getVoltage() - rowNeutral[row].getVoltage());
        supplyVolts = (float) Math.abs(supplyActive.getVoltage() - supplyNeutral.getVoltage());

        if (++syncTimer >= 10) {
            syncTimer = 0;
            if (readingsChanged())
                sendData();
        }
    }

    private float voltsLeft(int way) {
        int row = rowOf(way);
        double volts = breakers[way].getNode2().getVoltage() - rowNeutral[row].getVoltage();
        return (float) (Math.abs(volts) / BreakerSections.NOMINAL[row]);
    }

    private void rcdTick(int way) {
        int[] timer = testTimer();
        if (timer[way] > 0 && --timer[way] == 0)
            rcdTest[way].setState(false);
        SwitchedWire active = rcdActive[way], neutral = rcdNeutral[way];
        if (!active.getState()) {
            amps()[way] = 0;
            leak()[way] = 0;
            leakTicks()[way] = 0;
            return;
        }
        if (!Rcd.settled(active, neutral))
            return;
        amps()[way] = (float) Math.abs(active.current());
        leak()[way] = (float) (Rcd.leakage(active, neutral) * 1000);
        if (Rcd.leaking(active, neutral)) {
            if (++leakTicks()[way] >= Rcd.TRIP_TICKS)
                trip(way);
        } else {
            leakTicks()[way] = 0;
        }
    }

    private void trip(int way) {
        trippedMask |= 1 << way;
        onMask &= ~(1 << way);
        heat()[way] = 0;
        leakTicks()[way] = 0;
        testTimer()[way] = 0;
        float load = amps()[way];
        amps()[way] = 0;
        leak()[way] = 0;
        applySwitches();
        play(BreakerRegistry.TRIP.get(), 0.6f, hasRcd(way) ? 0.85f : 1.0f, way);
        if (!hasRcd(way) && load > rating(way) * 3f)
            sparks(wayPoint(way), load);
        setChanged();
        sendData();
    }

    private boolean readingsChanged() {
        int n = slots();
        if (sentAmps == null || sentAmps.length != n)
            sentAmps = new float[n];
        boolean changed = Math.abs(supplyVolts - sentSupply) > Math.max(1f, sentSupply * 0.03f);
        float[] a = amps();
        for (int i = 0; i < n; i++)
            changed |= Math.abs(a[i] - sentAmps[i]) > Math.max(0.05f, sentAmps[i] * 0.05f);
        if (sentRowVolts == null)
            sentRowVolts = new float[BreakerSections.COUNT];
        float[] v = rowVolts();
        for (int row = 0; row < v.length; row++)
            changed |= Math.abs(v[row] - sentRowVolts[row]) > Math.max(0.2f, sentRowVolts[row] * 0.02f);
        if (changed) {
            System.arraycopy(v, 0, sentRowVolts, 0, v.length);
            sentSupply = supplyVolts;
            System.arraycopy(a, 0, sentAmps, 0, n);
        }
        return changed;
    }

    public float supplyVolts() {
        return supplyVolts;
    }

    public float leakMilliamps(int way) {
        return way >= 0 && way < slots() ? leak()[way] : 0;
    }

    public float totalAmps() {
        float sum = 0;
        float[] a = amps();
        for (int way = 0; way < a.length; way++)
            if (!hasRcd(way))
                sum += a[way];
        return sum;
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(BreakerBoxBlock.HORIZONTAL_FACING) ? state.getValue(BreakerBoxBlock.HORIZONTAL_FACING) : Direction.NORTH;
    }

    public Vec3 boxPoint(double u, double yPx, double zPx) {
        double x = BreakerLayout.modelX(u) / 16, z = zPx / 16;
        double wx, wz;
        switch (facing()) {
            case EAST -> { wx = 1 - z; wz = x; }
            case SOUTH -> { wx = 1 - x; wz = 1 - z; }
            case WEST -> { wx = z; wz = 1 - x; }
            default -> { wx = x; wz = z; }
        }
        BlockPos block = BreakerLayout.blockOf(u) == 0 ? worldPosition
                : worldPosition.relative(LargeBreakerBoxBlock.rightOf(facing()));
        return new Vec3(block.getX() + wx, block.getY() + yPx / 16, block.getZ() + wz);
    }

    protected Vec3 wayPoint(int way) {
        return boxPoint(layout().slotCentreU(way), BreakerLayout.TOGGLE_Y, BreakerLayout.BODY_FRONT_Z);
    }

    protected Vec3 mainPoint() {
        return boxPoint(layout().mainCentreU(), BreakerLayout.TOGGLE_Y, BreakerLayout.BODY_FRONT_Z);
    }

    private void sparks(Vec3 at, float load) {
        if (!(level instanceof ServerLevel server))
            return;
        int count = 3 + Math.min(12, (int) (load / 6f));
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, count, 0.05, 0.05, 0.05, 0.1);
        if (load > 60f)
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.03, 0.03, 0.03, 0.01);
    }

    private void play(SoundEvent sound, float volume, float pitch, int way) {
        if (level == null || level.isClientSide)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v <= 0)
            return;
        Vec3 at = way < 0 ? mainPoint() : wayPoint(way);
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, v,
                pitch * (0.95f + level.random.nextFloat() * 0.1f));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (!level.isClientSide) {
            if (legacyDrops != null) {
                for (ItemStack item : legacyDrops)
                    Block.popResource(level, worldPosition, item);
                legacyDrops = null;
                setChanged();
                sendData();
            }
            return;
        }
        int n = slots();
        if (toggle == null || toggle.length != n) {
            toggle = new float[n];
            prevToggle = new float[n];
            animInit = false;
        }
        if (!animInit) {
            for (int way = 0; way < n; way++)
                toggle[way] = prevToggle[way] = toggleTarget(way);
            mainToggle = prevMainToggle = mainOn() ? 1 : -1;
            animInit = true;
        }
        for (int way = 0; way < n; way++) {
            prevToggle[way] = toggle[way];
            toggle[way] += (toggleTarget(way) - toggle[way]) * 0.7f;
        }
        prevMainToggle = mainToggle;
        mainToggle += ((mainOn() ? 1 : -1) - mainToggle) * 0.7f;
    }

    private float toggleTarget(int way) {
        if (isTripped(way))
            return -0.6f;
        return isOn(way) ? 1 : -1;
    }

    public float togglePosition(int way, float partialTicks) {
        if (toggle == null || way >= toggle.length)
            return isOn(way) ? 1 : -1;
        return Mth.lerp(partialTicks, prevToggle[way], toggle[way]);
    }

    public float mainToggle(float partialTicks) {
        if (!animInit)
            return mainOn() ? 1 : -1;
        return Mth.lerp(partialTicks, prevMainToggle, mainToggle);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.breaker.";
        line(tooltip, 0, Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "goggles.supply", String.format(Locale.ROOT, "%.0f V", supplyVolts))
                .withStyle(ChatFormatting.GRAY));
        line(tooltip, 1, Component.translatable(s + "goggles.main", onOff(mainOn())).withStyle(ChatFormatting.GRAY));
        if (sectionLines(tooltip, true))
            line(tooltip, 1, Component.translatable(s + "goggles.reset").withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    protected boolean sectionLines(List<Component> tooltip, boolean empty) {
        boolean anyTripped = false;
        for (int row = 0; row < BreakerSections.COUNT; row++) {
            float v = rowVolts(row);
            line(tooltip, 1, Component.translatable("pgsparky.distribution_board.goggles.row", BreakerSections.NAMES[row],
                    Component.literal(String.format(Locale.ROOT, v < 20 ? "%.1f V" : "%.0f V", v)).withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.GRAY));
            if (row == BreakerSections.V240 && (empty || isOccupied(rcdHole())))
                anyTripped |= wayLine(tooltip, rcdHole(), 0, 2);
            for (int way = 0; way < ways(); way++)
                if (rowOf(way) == row && (empty || isOccupied(way)))
                    anyTripped |= wayLine(tooltip, way, way + 1, 2);
        }
        return anyTripped;
    }

    protected boolean wayLine(List<Component> tooltip, int way, int number, int indent) {
        String s = "pgsparky.breaker.";
        MutableComponent state;
        boolean tripped = false;
        if (hasRcd(way)) {
            MutableComponent condition;
            if (isTripped(way)) {
                condition = Component.translatable(s + "state.tripped").withStyle(ChatFormatting.RED);
                tripped = true;
            } else if (isOn(way)) {
                condition = Component.translatable(s + "state.rcd_on", ampsText(amps(way)),
                        String.format(Locale.ROOT, "%.0f mA", leak()[way])).withStyle(ChatFormatting.AQUA);
            } else {
                condition = Component.translatable(s + "state.off").withStyle(ChatFormatting.DARK_GRAY);
            }

            state = way == rcdHole() ? condition
                    : Component.translatable(s + "state.rcd").withStyle(ChatFormatting.GOLD).append(" ").append(condition);
        } else {
            if (protectingRcd(way) >= 0)
                indent++;
            if (!hasBreaker(way)) {
                state = Component.translatable(s + "state.empty").withStyle(ChatFormatting.DARK_GRAY);
            } else {
                MutableComponent size = Component.literal(BreakerRatings.label(rating(way))).withStyle(ChatFormatting.GOLD);
                MutableComponent condition;
                if (isTripped(way)) {
                    condition = Component.translatable(s + "state.tripped").withStyle(ChatFormatting.RED);
                    tripped = true;
                } else if (isOn(way)) {
                    condition = Component.translatable(s + "state.on", ampsText(amps(way))).withStyle(ChatFormatting.AQUA);
                } else {
                    condition = Component.translatable(s + "state.off").withStyle(ChatFormatting.DARK_GRAY);
                }
                state = size.append(" ").append(condition);
            }
        }
        line(tooltip, indent, (way == rcdHole() ? Component.translatable(s + "goggles.rcd_hole")
                : Component.translatable(s + "goggles.way", number)).withStyle(ChatFormatting.GRAY)
                .append(" ").append(state));
        return tripped;
    }

    protected static void line(List<Component> tooltip, int indent, Component text) {
        tooltip.add(Component.literal("    " + "  ".repeat(indent)).append(text));
    }

    protected static String ampsText(float a) {
        return String.format(Locale.ROOT, a < 10 ? "%.2f A" : "%.1f A", a);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Layout", LAYOUT);
        tag.putBoolean("MainOff", mainOff);
        tag.putIntArray("Ratings", ratings());
        tag.putInt("Rcds", rcdMask);
        tag.putInt("On", onMask);
        tag.putInt("Tripped", trippedMask);
        if (clientPacket) {
            tag.putFloat("SupplyV", supplyVolts);
            float[] v = rowVolts();
            for (int row = 0; row < v.length; row++)
                tag.putFloat("RowV" + row, v[row]);
            float[] a = amps();
            for (int i = 0; i < a.length; i++)
                tag.putFloat("I" + i, a[i]);
            float[] l = leak();
            for (int i = 0; i < l.length; i++)
                if (hasRcd(i))
                    tag.putFloat("Leak" + i, l[i]);
        } else {
            float[] h = heat();
            for (int i = 0; i < h.length; i++)
                if (h[i] > 0)
                    tag.putFloat("Heat" + i, h[i]);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (!clientPacket)
            upgrade(tag);

        int[] r = ratings();
        int mask = (1 << r.length) - 1;
        rcdMask = tag.getInt("Rcds") & mask;
        int[] saved = tag.getIntArray("Ratings");
        for (int i = 0; i < r.length; i++)
            r[i] = (rcdMask & (1 << i)) == 0 && i < saved.length && saved[i] > 0 ? BreakerRatings.clamp(saved[i]) : 0;
        onMask = tag.getInt("On") & mask;
        trippedMask = tag.getInt("Tripped") & mask;
        mainOff = tag.getBoolean("MainOff");
        super.read(tag, registries, clientPacket);
        rebuildIfNeeded();
        if (clientPacket) {
            supplyVolts = tag.getFloat("SupplyV");
            float[] v = rowVolts();
            for (int row = 0; row < v.length; row++)
                v[row] = tag.getFloat("RowV" + row);
            float[] a = amps();
            for (int i = 0; i < a.length; i++)
                a[i] = tag.getFloat("I" + i);
            float[] l = leak();
            for (int i = 0; i < l.length; i++)
                l[i] = tag.getFloat("Leak" + i);
        } else {
            float[] h = heat();
            for (int i = 0; i < h.length; i++)
                h[i] = tag.getFloat("Heat" + i);
            applySwitches();
        }
    }

    protected void upgrade(CompoundTag tag) {
        if (tag.getInt("Layout") >= LAYOUT)
            return;

        moveRcdToHole(tag, 0);
        int on = tag.getInt("On");
        for (int way = 0; way < ways(); way++)
            if (rowOf(way) != BreakerSections.V240)
                on &= ~(1 << way);
        tag.putInt("On", on);
    }

    protected final void moveRcdToHole(CompoundTag tag, int from) {
        int[] first = rowFirst();
        int rcds = tag.getInt("Rcds"), on = tag.getInt("On"), tripped = tag.getInt("Tripped");
        int hole = 1 << rcdHole();
        boolean moved = (rcds & hole) != 0;
        for (int way = first[BreakerSections.V12] - 1; way >= from; way--) {
            int bit = 1 << way;
            boolean in240 = way >= first[BreakerSections.V240];
            if ((rcds & bit) == 0 || moved && !in240)
                continue;
            if (!moved) {
                rcds |= hole;
                on = (on & bit) != 0 ? on | hole : on & ~hole;
                tripped = (tripped & bit) != 0 ? tripped | hole : tripped & ~hole;
                moved = true;
            } else {
                if (legacyDrops == null)
                    legacyDrops = new ArrayList<>();
                legacyDrops.add(new ItemStack(BreakerRegistry.RCD.get()));
            }
            rcds &= ~bit;
            on &= ~bit;
            tripped &= ~bit;
        }
        tag.putInt("Rcds", rcds);
        tag.putInt("On", on);
        tag.putInt("Tripped", tripped);
    }
}
