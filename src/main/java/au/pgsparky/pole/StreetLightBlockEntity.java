package au.pgsparky.pole;

import au.pgsparky.block.LightProjector;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.led.LedDriver;
import au.pgsparky.led.LedLight;
import au.pgsparky.led.LedRegistry;
import au.pgsparky.registry.ModSounds;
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

public class StreetLightBlockEntity extends ElectricBlockEntity {
    private static final int LOAD_GRACE_TICKS = 60;
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private ElectricWire load;

    private final RandomSource random;
    private final LedDriver driver;
    private final SodiumLamp sodium;
    private final LightProjector projector = new LightProjector();
    private double lastVoltage;
    private int graceTicks;

    private float brightness, warmth;
    private float sentBrightness = -1, sentWarmth = -1;
    private int syncTimer;

    private float glow, prevGlow;

    public StreetLightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.random = RandomSource.create(pos.asLong() * 0x9E3779B97F4A7C15L ^ System.nanoTime());
        this.driver = new LedDriver(random);
        this.sodium = new SodiumLamp(random);
        setLazyTickRate(20);
    }

    public StreetLightKind kind() {
        return getBlockState().getBlock() instanceof StreetLightBlock block ? block.kind() : StreetLightKind.LED;
    }

    private double ratedResistance() {
        return StreetLightBlock.RATED_VOLTAGE * StreetLightBlock.RATED_VOLTAGE / kind().ratedPower;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);

        load = builder.connect((float) ratedResistance() * 20f, builder.terminalNode(0), builder.terminalNode(1));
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
        double ratio = volts / StreetLightBlock.RATED_VOLTAGE;

        boolean draws;
        LedLight light;
        if (kind() == StreetLightKind.SODIUM) {
            switch (sodium.tick(ratio)) {
                case IGNITE -> play(ModSounds.STARTER.get(), 0.25f, 0.7f);
                case STRIKE -> play(ModSounds.STRIKE.get(), 0.35f, 0.6f);
                case OUT -> play(ModSounds.OFF.get(), 0.3f, 0.6f);
                case NONE -> {}
            }
            draws = sodium.drawsPower();
            light = sodium.light();
            brightness = sodium.brightness();
            warmth = sodium.warmth();
        } else {
            var startCfg = SparkyConfig.SERVER.startupVolume;
            switch (driver.tick(ratio)) {
                case STARTED -> play(LedRegistry.LED_CLICK.get(), 0.05f * (float) SparkyConfig.get(startCfg), 1f);
                case HICCUP -> play(LedRegistry.LED_CLICK.get(), 0.04f * (float) SparkyConfig.get(startCfg), 1f);
                case FAULT -> play(LedRegistry.LED_FAULT.get(), 0.3f, 1f);
                case NONE -> {}
            }
            draws = driver.drawsPower();
            light = driver.light();
            brightness = light.brightness();
            warmth = 1f;
        }
        double target = draws ? ratedResistance() : ratedResistance() * 20;
        if (Math.abs(load.getResistance() - target) > 1e-3)
            load.setResistance((float) target);

        BlockState state = getBlockState();
        if (state.hasProperty(LedLight.PROPERTY) && state.getValue(LedLight.PROPERTY) != light) {
            level.setBlock(worldPosition, state.setValue(LedLight.PROPERTY, light), SET_FLAGS);
            setChanged();
        }
        if (++syncTimer >= 5) {
            syncTimer = 0;
            if (Math.abs(brightness - sentBrightness) > 0.02f || Math.abs(warmth - sentWarmth) > 0.02f) {
                sentBrightness = brightness;
                sentWarmth = warmth;
                sendData();
            }
        }
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (level == null)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v > 0)
            level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, v, pitch * (0.95f + random.nextFloat() * 0.1f));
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
            projector.tick(this, light().powerLevel());
        } else {
            prevGlow = glow;

            glow += Mth.clamp(brightness - glow, -0.2f, 0.35f);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide)
            projector.lazyTick(this);
    }

    public float glow(float partialTicks) {
        return Mth.lerp(partialTicks, prevGlow, glow);
    }

    public float warmth() {
        return warmth;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat("Bright", brightness);
            tag.putFloat("Warmth", warmth);
            return;
        }
        var data = new CompoundTag();
        if (kind() == StreetLightKind.SODIUM)
            sodium.write(data);
        else
            driver.write(data);
        tag.put("Lamp", data);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            brightness = tag.getFloat("Bright");
            warmth = tag.getFloat("Warmth");
            return;
        }
        if (!tag.contains("Lamp"))
            return;
        CompoundTag data = tag.getCompound("Lamp");
        boolean wasLit;
        if (kind() == StreetLightKind.SODIUM) {
            wasLit = sodium.read(data);
            if (wasLit)
                sodium.resumeLit();
        } else {
            wasLit = driver.read(data);
            if (wasLit && driver.phase() == LedDriver.Phase.OFF)
                driver.resumeLit();
        }
        if (wasLit) {
            lastVoltage = StreetLightBlock.RATED_VOLTAGE;
            graceTicks = LOAD_GRACE_TICKS;
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1);
    }

    @Override
    public void remove() {
        if (level != null && !level.isClientSide)
            projector.remove(this);
        super.remove();
    }
}
