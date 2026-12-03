package au.pgsparky.led;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.sound.IHummingFixture;
import au.pgsparky.strip.fixture.strip.StripPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IMultipartSync;
import org.patryk3211.powergrid.electricity.base.ISynchronizedElement;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.electricity.light.factorylight.SharedFilamentWire;
import org.patryk3211.powergrid.electricity.light.factorylight.TopLevelSharedFilamentWire;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.patryk3211.powergrid.electricity.base.HorizontalAxisElectricBlock.HORIZONTAL_AXIS;

// Run wiring adapted from Power Grid's FactoryLightBlockEntity (Apache-2.0, patryk3211).
public abstract class LedPanelBlockEntity extends ElectricBlockEntity implements IMultipartSync, IHummingFixture {
    public static final float RATED_VOLTAGE = 120f;

    public static final float RATED_POWER = 8f;
    public static final float RATED_RESISTANCE = RATED_VOLTAGE * RATED_VOLTAGE / RATED_POWER;

    private static final float STANDBY_RESISTANCE = RATED_RESISTANCE * 20f;
    private static final int MAX_RUN = 256;
    private static final int LOAD_GRACE_TICKS = 60;
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final SharedFilamentWire load = new SharedFilamentWire();

    private TopLevelSharedFilamentWire masterLoad;

    private final RandomSource random;
    private final LedDriver driver;
    private double lastVoltage;
    private int graceTicks;

    private int orphanTicks;

    private float glow;
    private float prevGlow;
    private int tint = 0xFFFFFF;
    private int tintAge = Integer.MAX_VALUE;

    protected LedPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.random = RandomSource.create(pos.asLong() * 0x9E3779B97F4A7C15L ^ System.nanoTime());
        this.driver = new LedDriver(random);
        setLazyTickRate(20);
    }

    protected Direction.Axis axis() {
        return getBlockState().getValue(HORIZONTAL_AXIS);
    }

    protected StripPart part() {
        return getBlockState().getValue(StripPart.PROPERTY);
    }

    private boolean sameRun(BlockState state, Direction.Axis axis) {
        return state.is(getBlockState().getBlock()) && state.getValue(HORIZONTAL_AXIS) == axis;
    }

    @Nullable
    private BlockPos getController() {
        if(level == null)
            return null;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, -1);
            if(!level.isLoaded(pos))
                return null;
            var state = level.getBlockState(pos);
            if(!sameRun(state, axis))
                return null;
            if(state.getValue(StripPart.PROPERTY).isController())
                return pos;
        }
        return null;
    }

    @Nullable
    private LedPanelBlockEntity controllerEntity() {
        var pos = getController();
        if(pos == null || level == null)
            return null;
        return level.getBlockEntity(pos) instanceof LedPanelBlockEntity be ? be : null;
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        if(!part().isController())
            return new ProxyElectricBehaviour(this, this::getController);
        return super.specifyElectricBehaviour();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        masterLoad = new TopLevelSharedFilamentWire(builder.terminalNode(0), builder.terminalNode(1));
        builder.add(masterLoad);
    }

    private void spreadLoad() {
        if(level == null)
            return;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, 1);
            if(!level.isLoaded(pos))
                break;
            var state = level.getBlockState(pos);
            if(!sameRun(state, axis))
                break;
            if(level.getBlockEntity(pos) instanceof LedPanelBlockEntity be)
                be.load.setSimWire(masterLoad);
            if(!state.getValue(StripPart.PROPERTY).hasPositiveNeighbour())
                break;
        }
    }

    private void grabLoad() {
        var controller = controllerEntity();
        if(controller != null)
            load.setSimWire(controller.masterLoad);
    }

    @Override
    public void forSync(Consumer<ISynchronizedElement> consumer) {
        consumer.accept(electricBehaviour);
        if(level == null)
            return;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, 1);
            if(!level.isLoaded(pos))
                break;
            var state = level.getBlockState(pos);
            if(!sameRun(state, axis))
                break;
            if(level.getBlockEntity(pos) instanceof LedPanelBlockEntity be)
                consumer.accept(be.electricBehaviour);
            if(!state.getValue(StripPart.PROPERTY).hasPositiveNeighbour())
                break;
        }
    }

    @Override
    public void tick() {
        boolean server = level != null && !level.isClientSide;
        if(server && load.getSimWire() == null) {
            if(part().isController()) {
                load.setSimWire(masterLoad);
                spreadLoad();
            } else {
                grabLoad();
            }
        }

        super.tick();

        boolean shouldBeController = part().isController();
        boolean isController = !(electricBehaviour instanceof ProxyElectricBehaviour);
        if(shouldBeController != isController) {
            var wires = electricBehaviour.wires();
            var old = electricBehaviour;
            if(shouldBeController) {
                electricBehaviour = new ElectricBehaviour(this);
            } else {
                old.pause();
                electricBehaviour = new ProxyElectricBehaviour(this, this::getController);
            }
            electricBehaviour.inheritConnections(old);
            removeBehaviour(ElectricBehaviour.TYPE);
            attachBehaviourLate(electricBehaviour);

            wires.forEach(TransmissionLinePart::refreshEndpointNodes);
            old.remove();
            if(shouldBeController) {
                load.setSimWire(masterLoad);
                spreadLoad();
            } else {
                load.setSimWire(null);
                grabLoad();
            }
        }

        if(level != null && level.isClientSide)
            clientTick();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;

        if(part().isController()) {
            if(load.getSimWire() != masterLoad) {
                load.setSimWire(masterLoad);
                spreadLoad();
            }
        } else {
            var controller = controllerEntity();
            if(controller != null && load.getSimWire() != controller.masterLoad)
                load.setSimWire(controller.masterLoad);
        }
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if(level == null || level.isClientSide)
            return;
        if(!part().isController()) {
            if(++orphanTicks > 40) {
                orphanTicks = 0;
                apply(LedLight.OFF, false);
            }
            return;
        }

        double volts = lastVoltage;
        if(load.isConverged())
            volts = Math.sqrt(Math.max(0, load.power()) * load.getResistance());
        else if(load.getNetwork() == null)
            volts = 0;
        if(!Double.isFinite(volts))
            volts = 0;
        if(graceTicks > 0) {
            graceTicks--;

            if(volts == 0)
                volts = lastVoltage;
        }
        lastVoltage = volts;

        if(driver.phase() == LedDriver.Phase.OFF && (light().isLit() || nextInRunLit()))
            driver.resumeLit();

        var event = driver.tick(volts / RATED_VOLTAGE);
        BlockPos last = applyToRun(driver.light(), driver.drawsPower());

        var startCfg = SparkyConfig.SERVER.startupVolume;
        switch(event) {
            case STARTED -> play(LedRegistry.LED_CLICK, 0.04f * (float) SparkyConfig.get(startCfg), last);
            case HICCUP -> play(LedRegistry.LED_CLICK, 0.03f * (float) SparkyConfig.get(startCfg), last);
            case FAULT -> play(LedRegistry.LED_FAULT, 0.3f, last);
            case NONE -> {}
        }
    }

    private boolean nextInRunLit() {
        if(level == null || !part().hasPositiveNeighbour())
            return false;
        var next = level.getBlockState(worldPosition.relative(axis(), 1));
        return sameRun(next, axis()) && next.getValue(LedLight.PROPERTY).isLit();
    }

    private BlockPos applyToRun(LedLight light, boolean drawing) {
        apply(light, drawing);
        var last = worldPosition;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN && level != null; ++i) {
            pos = pos.relative(axis, 1);
            if(!level.isLoaded(pos))
                break;
            var state = level.getBlockState(pos);
            if(!sameRun(state, axis))
                break;
            if(level.getBlockEntity(pos) instanceof LedPanelBlockEntity be) {
                be.apply(light, drawing);
                be.orphanTicks = 0;
                last = pos;
            }
            if(!state.getValue(StripPart.PROPERTY).hasPositiveNeighbour())
                break;
        }
        return last;
    }

    private void apply(LedLight light, boolean drawing) {
        if(level == null || level.isClientSide)
            return;
        double target = drawing ? RATED_RESISTANCE : STANDBY_RESISTANCE;
        if(Math.abs(load.getResistance() - target) > 1e-3)
            load.setResistance(target);
        if(!load.getState())
            load.setState(true);
        var state = getBlockState();
        if(state.hasProperty(LedLight.PROPERTY) && state.getValue(LedLight.PROPERTY) != light) {
            level.setBlock(worldPosition, state.setValue(LedLight.PROPERTY, light), SET_FLAGS);
            setChanged();
        }
    }

    private void play(Supplier<SoundEvent> sound, float volume, BlockPos runEnd) {
        if(level == null)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if(v <= 0)
            return;
        var a = worldPosition.getCenter();
        var b = runEnd.getCenter();
        level.playSound(null, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, sound.get(), SoundSource.BLOCKS,
                v, 0.9f + random.nextFloat() * 0.2f);
    }

    public LedLight light() {
        var state = getBlockState();
        return state.hasProperty(LedLight.PROPERTY) ? state.getValue(LedLight.PROPERTY) : LedLight.OFF;
    }

    public int getPowerLevel() {
        return light().powerLevel();
    }

    private void clientTick() {
        prevGlow = glow;
        float target = light().brightness();

        glow += Mth.clamp(target - glow, -0.2f, 0.35f);
        if(++tintAge > 40) {
            tint = computeTint();
            tintAge = 0;
        }
        HumTracker.update(this, isHumming());
    }

    public float glow(float partialTicks) {
        return Mth.lerp(partialTicks, prevGlow, glow);
    }

    public int tint() {
        return tint;
    }

    private static final int[] WHITES = {0xEAF1FF, 0xF3F7FF, 0xFFFFFF, 0xFFFBF3, 0xFFF6EA};

    private int computeTint() {
        if(level == null || !SparkyConfig.get(SparkyConfig.CLIENT.ledColourVariation))
            return 0xFFFFFF;

        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < 64; i++) {
            var next = pos.relative(axis, -1);
            if(!sameRun(level.getBlockState(next), axis))
                break;
            pos = next;
        }
        long h = pos.asLong() * 0x2545F4914F6CDD1DL;
        h ^= h >>> 29;
        return WHITES[(int) Math.floorMod(h, (long) WHITES.length)];
    }

    @Override
    public boolean isHumming() {
        var state = getBlockState();
        return state.hasProperty(StripPart.PROPERTY) && state.getValue(StripPart.PROPERTY).isController()
                && light().isLit() && SparkyConfig.get(SparkyConfig.CLIENT.ledWhineVolume) > 0;
    }

    @Override
    public float humPitch() {
        long h = worldPosition.asLong() * 0x9E3779B97F4A7C15L;
        return 0.94f + ((h >>> 40) & 0xFF) / 255f * 0.12f;
    }

    @Override
    public SoundEvent humSound() {
        return LedRegistry.LED_WHINE.get();
    }

    @Override
    public float humGain() {
        return (float) SparkyConfig.get(SparkyConfig.CLIENT.ledWhineVolume);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        var data = new CompoundTag();
        driver.write(data);
        tag.put("LedDriver", data);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if(!tag.contains("LedDriver"))
            return;
        boolean wasLit = driver.read(tag.getCompound("LedDriver"));
        if(!clientPacket && wasLit && driver.phase() == LedDriver.Phase.OFF) {
            driver.resumeLit();
            lastVoltage = RATED_VOLTAGE;
            graceTicks = LOAD_GRACE_TICKS;
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.25);
    }

    @Override
    public void remove() {
        load.setSimWire(null);
        if(level != null && level.isClientSide)
            HumTracker.update(this, false);
        super.remove();
    }
}
