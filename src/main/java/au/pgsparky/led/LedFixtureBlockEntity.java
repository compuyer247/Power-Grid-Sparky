package au.pgsparky.led;

import au.pgsparky.block.IProjectsLight;
import au.pgsparky.block.LightProjector;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.sound.IHummingFixture;
import net.minecraft.core.BlockPos;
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
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import java.util.function.Supplier;

public class LedFixtureBlockEntity extends ElectricBlockEntity implements IHummingFixture {
    public static final float RATED_VOLTAGE = LedPanelBlockEntity.RATED_VOLTAGE;
    private static final int LOAD_GRACE_TICKS = 60;
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private ElectricWire load;

    private final RandomSource random;
    private final LedDriver driver;
    private final LightProjector projector = new LightProjector();
    private double lastVoltage;
    private int graceTicks;

    private float glow;
    private float prevGlow;

    public LedFixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.random = RandomSource.create(pos.asLong() * 0x9E3779B97F4A7C15L ^ System.nanoTime());
        this.driver = new LedDriver(random);
        setLazyTickRate(20);
    }

    private float ratedPower() {
        return getBlockState().getBlock() instanceof ILedFixture fixture ? fixture.ratedPower() : 10f;
    }

    private double ratedResistance() {
        return RATED_VOLTAGE * RATED_VOLTAGE / ratedPower();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);

        load = builder.connect((float) ratedResistance() * 20f, builder.terminalNode(0), builder.terminalNode(1));
    }

    private boolean projects() {
        return getBlockState().getBlock() instanceof IProjectsLight;
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if (level == null || level.isClientSide || load == null)
            return;
        double volts = lastVoltage;
        if (load.isConverged())
            volts = Math.abs(load.potentialDifference());
        else if (load.getNetwork() == null)
            volts = 0;
        if (!Double.isFinite(volts))
            volts = 0;
        if (graceTicks > 0) {
            graceTicks--;

            if (volts == 0)
                volts = lastVoltage;
        }
        lastVoltage = volts;

        var event = driver.tick(volts / RATED_VOLTAGE);
        double target = driver.drawsPower() ? ratedResistance() : ratedResistance() * 20;
        if (Math.abs(load.getResistance() - target) > 1e-3)
            load.setResistance(target);
        BlockState state = getBlockState();
        LedLight light = driver.light();
        if (state.hasProperty(LedLight.PROPERTY) && state.getValue(LedLight.PROPERTY) != light) {
            level.setBlock(worldPosition, state.setValue(LedLight.PROPERTY, light), SET_FLAGS);
            setChanged();
        }

        var startCfg = SparkyConfig.SERVER.startupVolume;
        switch (event) {
            case STARTED -> play(LedRegistry.LED_CLICK, 0.04f * (float) SparkyConfig.get(startCfg));
            case HICCUP -> play(LedRegistry.LED_CLICK, 0.03f * (float) SparkyConfig.get(startCfg));
            case FAULT -> play(LedRegistry.LED_FAULT, 0.3f);
            case NONE -> {}
        }
    }

    private void play(Supplier<SoundEvent> sound, float volume) {
        if (level == null)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v > 0)
            level.playSound(null, worldPosition, sound.get(), SoundSource.BLOCKS, v, 0.9f + random.nextFloat() * 0.2f);
    }

    public LedLight light() {
        BlockState state = getBlockState();
        return state.hasProperty(LedLight.PROPERTY) ? state.getValue(LedLight.PROPERTY) : LedLight.OFF;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (!level.isClientSide) {
            if (projects())
                projector.tick(this, light().powerLevel());
        } else {
            prevGlow = glow;
            float target = light().brightness();

            glow += Mth.clamp(target - glow, -0.2f, 0.35f);
            HumTracker.update(this, isHumming());
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide && projects())
            projector.lazyTick(this);
    }

    public float glow(float partialTicks) {
        return Mth.lerp(partialTicks, prevGlow, glow);
    }

    private static final int[] WHITES = {0xEAF1FF, 0xF3F7FF, 0xFFFFFF, 0xFFFBF3, 0xFFF6EA};

    public int tint() {
        if (!SparkyConfig.get(SparkyConfig.CLIENT.ledColourVariation))
            return 0xFFFFFF;
        long h = worldPosition.asLong() * 0x2545F4914F6CDD1DL;
        h ^= h >>> 29;
        return WHITES[(int) Math.floorMod(h, (long) WHITES.length)];
    }

    @Override
    public boolean isHumming() {
        return light().isLit() && SparkyConfig.get(SparkyConfig.CLIENT.ledWhineVolume) > 0;
    }

    @Override
    public float humPitch() {
        long h = worldPosition.asLong() * 0x9E3779B97F4A7C15L;
        return 1.0f + ((h >>> 40) & 0xFF) / 255f * 0.15f;
    }

    @Override
    public SoundEvent humSound() {
        return LedRegistry.LED_WHINE.get();
    }

    @Override
    public float humGain() {
        return (float) SparkyConfig.get(SparkyConfig.CLIENT.ledWhineVolume) * 0.7f;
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
        if (!tag.contains("LedDriver"))
            return;
        boolean wasLit = driver.read(tag.getCompound("LedDriver"));
        if (!clientPacket && wasLit && driver.phase() == LedDriver.Phase.OFF) {
            driver.resumeLit();
            lastVoltage = RATED_VOLTAGE;
            graceTicks = LOAD_GRACE_TICKS;
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.5);
    }

    @Override
    public void remove() {
        if (level != null) {
            if (level.isClientSide)
                HumTracker.update(this, false);
            else if (projects())
                projector.remove(this);
        }
        super.remove();
    }
}
