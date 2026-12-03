package au.pgsparky.tube;

import au.pgsparky.block.FluorescentFixtureBlockEntity;
import au.pgsparky.block.LampState;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.registry.ModItems;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.strip.client.StripPartials;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.light.bulb.IFixtureEntity;
import org.patryk3211.powergrid.electricity.light.bulb.LightBulbState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class FluorescentTubeState extends LightBulbState {
    public enum Phase { OFF, PREHEAT, FLASH, SETTLING, ON, FLUTTER }

    private static final int LOAD_GRACE_TICKS = 60;
    private static final int BURNOUT_STRESS = 60;

    private static final class Tube {
        boolean present;
        boolean burnt;

        float wear;

        @Nullable DyeColor color;

        float pitch = 1f;

        float tolerance = 1f;

        Phase phase = Phase.OFF;
        LampState visual = LampState.OFF;
        boolean dim;
        int timer;
        int attempts;
        int plannedFails;
        int armTicks;
        int armTarget = -1;
        int lowTicks;
        int stress;
        int soundCooldown;

        boolean lit() {
            return phase == Phase.ON || phase == Phase.SETTLING || phase == Phase.FLUTTER;
        }

        boolean alive() {
            return present && !burnt;
        }

        CompoundTag write() {
            var tag = new CompoundTag();
            tag.putBoolean("Present", present);
            tag.putBoolean("Burnt", burnt);
            tag.putFloat("Wear", wear);
            tag.putFloat("Pitch", pitch);
            tag.putFloat("Tolerance", tolerance);
            tag.putBoolean("Lit", lit());
            if (color != null)
                tag.putInt("Color", color.getId());
            tag.putBoolean("Dim", dim);
            return tag;
        }

        void read(CompoundTag tag) {
            present = !tag.contains("Present") || tag.getBoolean("Present");
            burnt = tag.getBoolean("Burnt");
            wear = tag.getFloat("Wear");
            pitch = tag.contains("Pitch") ? tag.getFloat("Pitch") : 1f;
            tolerance = tag.contains("Tolerance") ? tag.getFloat("Tolerance") : 1f;
            dim = tag.getBoolean("Dim");
            color = tag.contains("Color") ? DyeColor.byId(tag.getInt("Color")) : null;
        }
    }

    private final RandomSource random;
    private final Tube[] tubes;

    private double lastVoltage;
    private int graceTicks;
    private Float ambient;
    private boolean popEffect;

    public <F extends SmartBlockEntity & IFixtureEntity> FluorescentTubeState(FluorescentTubeItem item, F fixture) {
        super(item, fixture);
        this.random = RandomSource.create(fixture.getBlockPos().asLong() * 0x9E3779B97F4A7C15L ^ System.nanoTime());
        int capacity = fixture instanceof ITubeFixture tubeFixture ? Math.max(1, tubeFixture.tubeCapacity()) : 1;
        this.tubes = new Tube[capacity];
        for (int i = 0; i < capacity; i++)
            tubes[i] = new Tube();

        fit(tubes[0], -1, null);
    }

    public int capacity() {
        return tubes.length;
    }

    public int presentCount() {
        int n = 0;
        for (Tube tube : tubes)
            if (tube.present)
                n++;
        return n;
    }

    private int aliveCount() {
        int n = 0;
        for (Tube tube : tubes)
            if (tube.alive())
                n++;
        return n;
    }

    public boolean hasFreeSocket() {
        for (Tube tube : tubes)
            if (!tube.present || tube.burnt)
                return true;
        return false;
    }

    private void fit(Tube tube, float wear, @Nullable DyeColor color) {
        tube.present = true;
        tube.color = color;
        tube.burnt = false;
        float r = random.nextFloat();

        tube.wear = wear >= 0 ? Mth.clamp(wear, 0f, 1f) : r * r * 0.4f;
        tube.pitch = 0.92f + random.nextFloat() * 0.16f;
        tube.tolerance = 0.95f + random.nextFloat() * 0.1f;
        tube.phase = Phase.OFF;
        tube.visual = LampState.OFF;
        tube.dim = false;
        tube.armTicks = 0;
        tube.armTarget = -1;
        tube.lowTicks = 0;
        tube.stress = 0;
    }

    public boolean insert(float wear, @Nullable DyeColor color) {
        Tube target = null;
        for (Tube tube : tubes) {
            if (!tube.present) {
                target = tube;
                break;
            }
        }
        if (target == null) {
            for (Tube tube : tubes) {
                if (tube.burnt) {
                    target = tube;
                    break;
                }
            }
        }
        if (target == null)
            return false;
        fit(target, wear, color);
        burned = aliveCount() == 0;
        return true;
    }

    public ItemStack removeOne() {
        Tube target = null;
        for (Tube tube : tubes)
            if (tube.present && tube.burnt)
                target = tube;
        boolean dead = target != null;
        if (target == null) {
            for (int i = tubes.length - 1; i >= 0; i--) {
                if (tubes[i].present) {
                    target = tubes[i];
                    break;
                }
            }
        }
        if (target == null)
            return ItemStack.EMPTY;
        ItemStack stack = dead ? new ItemStack(ModItems.DEAD_FLUORESCENT_TUBE.get()) : stackFor(target);
        target.present = false;
        target.burnt = false;
        target.phase = Phase.OFF;
        target.visual = LampState.OFF;
        burned = presentCount() > 0 && aliveCount() == 0;
        return stack;
    }

    public List<ItemStack> deadTubeStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (Tube tube : tubes)
            if (tube.present && tube.burnt)
                list.add(new ItemStack(ModItems.DEAD_FLUORESCENT_TUBE.get()));
        return list;
    }

    public List<ItemStack> workingTubeStacks() {
        List<ItemStack> list = new ArrayList<>();
        for (Tube tube : tubes)
            if (tube.alive())
                list.add(stackFor(tube));
        return list;
    }

    private ItemStack stackFor(Tube tube) {
        var stack = new ItemStack(item);
        FluorescentTubeItem.setWear(stack, tube.wear);
        TubeColors.set(stack, tube.color);
        return stack;
    }

    @Override
    public ItemStack toStack() {
        for (Tube tube : tubes)
            if (tube.alive())
                return stackFor(tube);
        return super.toStack();
    }

    public void setWear(int socket, float wear) {
        if (socket >= 0 && socket < tubes.length && wear >= 0)
            tubes[socket].wear = Mth.clamp(wear, 0f, 1f);
    }

    public void setTubeColor(int socket, @Nullable DyeColor color) {
        if (socket >= 0 && socket < tubes.length)
            tubes[socket].color = color;
    }

    @Nullable
    public DyeColor color(int socket) {
        return socket >= 0 && socket < tubes.length && tubes[socket].alive() ? tubes[socket].color : null;
    }

    public LampState lampState(int index) {
        if (index < 0 || index >= tubes.length)
            return LampState.EMPTY;
        Tube tube = tubes[index];
        if (!tube.present)
            return LampState.EMPTY;
        if (tube.burnt)
            return LampState.DEAD;
        return tube.visual;
    }

    public float humPitch() {
        for (Tube tube : tubes)
            if (tube.alive())
                return tube.pitch;
        return 1f;
    }

    private int powerLevel() {
        int level = 0;
        for (int i = 0; i < tubes.length; i++)
            level = Math.max(level, lampState(i).powerLevel());
        return level;
    }

    @Override
    public void tick() {
        if (burned)
            return;
        Level level = fixtureBE.getLevel();
        if (level == null || level.isClientSide)
            return;
        var filament = fixtureLogic.getFilament();
        if (filament == null)
            return;
        if (ambient == null)
            ambient = ThermalBehaviour.getAmbientTemperature(level, fixtureBE.getBlockPos());

        double volts = lastVoltage;
        if (filament.isConverged()) {
            volts = Math.sqrt(Math.max(0, filament.power()) * resistance());
        } else if (filament.getNetwork() == null) {
            volts = 0;
        }
        if (!Double.isFinite(volts))
            volts = 0;
        if (graceTicks > 0) {
            graceTicks--;

            if (volts == 0)
                volts = lastVoltage;
        }
        lastVoltage = volts;

        var cfg = SparkyConfig.SERVER;
        double ratio = volts / FluorescentTubeItem.RATED_VOLTAGE;
        double burnout = SparkyConfig.get(cfg.burnoutVoltage);
        boolean canStrike = ratio >= SparkyConfig.get(cfg.strikeVoltage);
        boolean sustained = ratio >= Math.min(SparkyConfig.get(cfg.sustainVoltage), SparkyConfig.get(cfg.strikeVoltage));
        double dimBelow = SparkyConfig.get(cfg.dimVoltage);

        boolean changed = false;
        boolean anyBurnt = false;
        for (Tube tube : tubes) {
            if (!tube.alive())
                continue;
            if (tube.soundCooldown > 0)
                tube.soundCooldown--;

            double limit = burnout * tube.tolerance;
            if (ratio >= 2.0)
                tube.stress += 25;
            else if (ratio >= limit)
                tube.stress += 1 + (int) ((ratio - limit) * 20);
            else if (tube.stress > 0)
                tube.stress--;
            if (tube.stress >= BURNOUT_STRESS) {
                burnOut(tube);
                anyBurnt = true;
                changed = true;
                continue;
            }

            tube.dim = tube.dim ? ratio < dimBelow + 0.02 : ratio < dimBelow - 0.02;

            LampState before = tube.visual;
            step(tube, canStrike, sustained);
            if (tube.visual == LampState.ON && tube.dim)
                tube.visual = LampState.DIM;
            else if (tube.visual == LampState.DIM && !tube.dim)
                tube.visual = LampState.ON;
            changed |= before != tube.visual;
        }

        if (anyBurnt) {
            burned = aliveCount() == 0;
            if (burned)
                filament.setState(false);
            popEffect = true;
            fixtureBE.notifyUpdate();
        }
        if (!burned) {
            double r = resistance();
            if (Math.abs(filament.getResistance() - r) > 1e-3)
                filament.setResistance(r);
        }
        if (changed)
            notifyFixture();
    }

    private void step(Tube tube, boolean canStrike, boolean sustained) {
        var cfg = SparkyConfig.SERVER;
        switch (tube.phase) {
            case OFF -> {
                if (sustained) {
                    if (tube.armTarget < 0)
                        tube.armTarget = 2 + random.nextInt(4);
                    if (++tube.armTicks >= tube.armTarget)
                        beginStart(tube, canStrike);
                } else {
                    tube.armTicks = 0;
                    tube.armTarget = -1;
                }
            }
            case PREHEAT -> {
                if (!keepGoing(tube, sustained))
                    break;
                if (--tube.timer <= 0)
                    attemptStrike(tube, canStrike);
            }
            case FLASH -> {
                if (!keepGoing(tube, sustained))
                    break;
                if (--tube.timer <= 0) {
                    tube.phase = Phase.PREHEAT;
                    tube.timer = 5 + random.nextInt(10) + Math.round(tube.wear * 8);
                    tube.visual = LampState.PREHEAT;
                    play(tube, StripRegistry.TUBE_STARTER, 0.07f * startup(), 0.15f);
                }
            }
            case SETTLING -> {
                if (!keepGoing(tube, sustained))
                    break;
                if (!tube.visual.isLit()) {
                    tube.visual = LampState.ON;
                } else if (random.nextFloat() < 0.16f + tube.wear * 0.3f) {
                    tube.visual = random.nextBoolean() ? LampState.OFF : LampState.PREHEAT;
                    playFlicker(tube);
                }
                if (--tube.timer <= 0) {
                    tube.phase = Phase.ON;
                    tube.visual = LampState.ON;
                }
            }
            case ON -> {
                if (!keepGoing(tube, sustained))
                    break;
                tube.visual = LampState.ON;
                if (SparkyConfig.get(cfg.agedTubeFlicker) && tube.wear > 0.75f) {
                    float chance = (float) (SparkyConfig.get(cfg.agedFlickerChance) * (tube.wear - 0.75f) * 4f);
                    if (random.nextFloat() < chance) {
                        tube.phase = Phase.FLUTTER;
                        tube.timer = 2 + random.nextInt(8);
                    }
                }
            }
            case FLUTTER -> {
                if (!keepGoing(tube, sustained))
                    break;
                if (!tube.visual.isLit()) {
                    tube.visual = LampState.ON;
                    playFlicker(tube);
                } else if (random.nextFloat() < 0.6f) {
                    tube.visual = random.nextFloat() < 0.7f ? LampState.OFF : LampState.PREHEAT;
                }
                if (--tube.timer <= 0) {
                    tube.phase = Phase.ON;
                    tube.visual = LampState.ON;
                }
            }
        }
    }

    private boolean keepGoing(Tube tube, boolean sustained) {
        if (sustained) {
            tube.lowTicks = 0;
            return true;
        }
        if (++tube.lowTicks < 3)
            return true;
        boolean wasLit = tube.lit();
        tube.phase = Phase.OFF;
        tube.visual = LampState.OFF;
        tube.armTicks = 0;
        tube.armTarget = -1;
        tube.lowTicks = 0;
        if (wasLit)
            play(tube, StripRegistry.TUBE_OFF, 0.25f, 0.1f);
        return false;
    }

    private static int between(RandomSource random, int min, int max) {
        return max <= min ? min : min + random.nextInt(max - min + 1);
    }

    private void beginStart(Tube tube, boolean canStrike) {
        var cfg = SparkyConfig.SERVER;
        tube.armTicks = 0;
        tube.armTarget = -1;
        if (SparkyConfig.get(cfg.instantStart) && canStrike) {
            tube.phase = Phase.ON;
            tube.visual = LampState.ON;
            play(tube, StripRegistry.TUBE_STRIKE, 0.08f * startup(), 0.08f);
            wearOneStart(tube);
            return;
        }
        int minFails = SparkyConfig.get(cfg.minFailedStrikes);
        int maxFails = Math.max(minFails, SparkyConfig.get(cfg.maxFailedStrikes));
        int minPre = SparkyConfig.get(cfg.minPreheatTicks);
        int maxPre = Math.max(minPre, SparkyConfig.get(cfg.maxPreheatTicks));

        tube.phase = Phase.PREHEAT;
        tube.attempts = 0;

        tube.plannedFails = between(random, minFails, maxFails) + random.nextInt(1 + Math.round(tube.wear * 4));
        if (SparkyConfig.get(cfg.coldStartPenalty) && ambient != null && ambient < 5f)
            tube.plannedFails += 1 + random.nextInt(3);
        tube.timer = between(random, minPre, maxPre) + Math.round(tube.wear * 10);
        tube.visual = LampState.PREHEAT;
        play(tube, StripRegistry.TUBE_STARTER, 0.1f * startup(), 0.15f);
    }

    private void attemptStrike(Tube tube, boolean canStrike) {
        tube.attempts++;
        boolean success;
        if (!canStrike)
            success = false;
        else if (tube.wear >= 1f)
            success = random.nextFloat() < 0.04f;
        else
            success = tube.attempts > tube.plannedFails;

        if (success) {
            tube.phase = Phase.SETTLING;
            tube.timer = 4 + random.nextInt(10) + Math.round(tube.wear * 16);
            tube.visual = LampState.ON;
            play(tube, StripRegistry.TUBE_STRIKE, 0.1f * startup(), 0.08f);
            wearOneStart(tube);
        } else {
            tube.phase = Phase.FLASH;
            tube.timer = 1 + random.nextInt(3);

            tube.visual = random.nextFloat() < 0.75f ? LampState.ON : LampState.PREHEAT;
            play(tube, StripRegistry.TUBE_PING, 0.07f * startup(), 0.2f);
        }
    }

    private void wearOneStart(Tube tube) {
        tube.wear = Math.min(1f, tube.wear + (float) SparkyConfig.get(SparkyConfig.SERVER.wearPerStart));
    }

    private void burnOut(Tube tube) {
        tube.burnt = true;
        tube.phase = Phase.OFF;
        tube.visual = LampState.OFF;
        tube.stress = 0;
        play(tube, StripRegistry.TUBE_POP, 0.55f, 0.1f);
    }

    private void notifyFixture() {
        if (fixtureBE instanceof ITubeFixture fixture)
            fixture.refreshLampState();
        else
            updatePowerLevel(powerLevel());
    }

    private void playFlicker(Tube tube) {
        if (tube.soundCooldown > 0)
            return;
        tube.soundCooldown = 3;
        play(tube, StripRegistry.TUBE_FLICKER, 0.14f, 0.25f);
    }

    private static float startup() {
        return (float) SparkyConfig.get(SparkyConfig.SERVER.startupVolume);
    }

    private void play(Tube tube, Supplier<SoundEvent> sound, float volume, float pitchSpread) {
        var level = fixtureBE.getLevel();
        if (level == null || level.isClientSide)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v <= 0)
            return;
        float p = tube.pitch * (1f + (random.nextFloat() - 0.5f) * pitchSpread);
        level.playSound(null, fixtureBE.getBlockPos(), sound.get(), SoundSource.BLOCKS, v, p);
    }

    @Override
    public float resistance() {
        int alive = aliveCount();
        return alive == 0 ? FluorescentTubeItem.RATED_RESISTANCE : FluorescentTubeItem.RATED_RESISTANCE / alive;
    }

    @Override
    public void write(CompoundTag nbt) {
        super.write(nbt);
        var data = new CompoundTag();
        var list = new ListTag();
        for (Tube tube : tubes)
            list.add(tube.write());
        data.put("Tubes", list);
        if (popEffect) {
            data.putBoolean("Pop", true);
            popEffect = false;
        }
        nbt.put("Fluorescent", data);
    }

    @Override
    public void read(CompoundTag nbt) {
        super.read(nbt);
        var level = fixtureBE.getLevel();
        boolean client = level != null && level.isClientSide;
        if (!nbt.contains("Fluorescent"))
            return;
        var data = nbt.getCompound("Fluorescent");
        var list = data.getList("Tubes", Tag.TAG_COMPOUND);
        boolean anyLit = false, recoloured = false;
        for (int i = 0; i < tubes.length; i++) {
            Tube tube = tubes[i];
            if (i >= list.size()) {
                tube.present = false;
                continue;
            }
            var tag = list.getCompound(i);
            boolean wasPresent = tube.present;
            DyeColor wasColor = tube.color;
            tube.read(tag);
            recoloured |= wasColor != tube.color;

            boolean savedLit = tag.contains("Lit") ? tag.getBoolean("Lit") : tag.getByte("Phase") == 3;
            if (!client && tube.alive() && savedLit && (tube.phase == Phase.OFF || !wasPresent)) {
                tube.phase = Phase.ON;
                tube.visual = tube.dim ? LampState.DIM : LampState.ON;
                anyLit = true;
            }
        }
        if (!client) {
            graceTicks = LOAD_GRACE_TICKS;
            if (anyLit)
                lastVoltage = FluorescentTubeItem.RATED_VOLTAGE;
        }

        if (client && recoloured)
            level.sendBlockUpdated(fixtureBE.getBlockPos(), fixtureBE.getBlockState(), fixtureBE.getBlockState(), 8);

        if (client && data.getBoolean("Pop") && !(fixtureBE instanceof FluorescentFixtureBlockEntity))
            popParticles(level);
    }

    private void popParticles(Level level) {
        var c = fixtureBE.getBlockPos().getCenter();
        level.addParticle(ParticleTypes.FLASH, c.x, c.y + 0.3, c.z, 0, 0, 0);
        for (int i = 0; i < 6; ++i) {
            level.addParticle(ParticleTypes.SMOKE,
                    c.x + (level.random.nextDouble() - 0.5) * 0.6, c.y + 0.3, c.z + (level.random.nextDouble() - 0.5) * 0.6,
                    0, 0.02, 0);
        }
    }

    @Override
    public float getAlpha() {
        return switch (powerLevel()) {
            case 2 -> 1f;
            case 1 -> 0.6f;
            default -> 0f;
        };
    }

    @Override
    public PartialModel getModel() {
        if (burned)
            return StripPartials.CFL_BROKEN;
        return powerLevel() > 0 ? StripPartials.CFL_ON : StripPartials.CFL_OFF;
    }

    @Override
    public PartialModel getDyedBulb() {
        return null;
    }

    @Override
    public @NotNull PartialModel getLightModel() {
        return StripPartials.CFL_LIGHT;
    }
}
