package au.pgsparky.distribution;

import au.pgsparky.breaker.BreakerTrip;
import au.pgsparky.breaker.ShortCircuits;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.switchboard.SwitchboardRegistry;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import java.util.List;
import java.util.Locale;

public class MainShutoffBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public static final int RATED_AMPS = 80;
    public static final float OUTPUT_VOLTS = 240f;

    public static final float[] INPUT_VOLTS = {240f, 480f, 1000f};
    private static final float POLE_RESISTANCE = 0.002f;

    private static final float WINDING_RESISTANCE = 0.03f;

    private static final float OVER_VOLTS = 276f, WAY_OVER_VOLTS = 324f;
    private static final int OVER_VOLT_TICKS = 10;

    private static final double JOULES_PER_PULSE = 3600;
    private static final int METER_SCREENS = 5, SCREEN_TICKS = 60, MANUAL_HOLD_TICKS = 200;

    private SwitchedWire lineIn, neutralIn;
    private FloatingNode inLine, inNeutral, outActive, outNeutral;

    private int builtSetting;

    private int setting;
    private MainBreaker breaker;
    private float heat;

    private double importKWh, exportKWh;

    private int overVoltTicks;
    private int syncTimer;
    private float sentAmps, sentIn, sentOut, sentWatts;
    private double sentImport, sentExport;

    private float inVolts, outVolts, amps;

    private float watts;
    private boolean overVoltTrip;

    private int screen, screenTimer, manualHold;
    private double pulseJoules;
    private int flashTicks;

    public MainShutoffBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public MainBreaker breaker() {
        return breaker == null ? MainBreaker.OFF : breaker;
    }

    public int setting() {
        return Math.max(0, Math.min(INPUT_VOLTS.length - 1, setting));
    }

    public float loadAmps() {
        return amps;
    }

    public float settingVolts() {
        return INPUT_VOLTS[setting()];
    }

    private float ratio() {
        return settingVolts() / OUTPUT_VOLTS;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        inLine = builder.terminalNode(0);
        inNeutral = builder.terminalNode(1);
        outActive = builder.terminalNode(2);
        outNeutral = builder.terminalNode(3);
        FloatingNode afterLine = builder.addInternalNode(), afterNeutral = builder.addInternalNode();
        boolean on = breaker() == MainBreaker.ON;
        lineIn = builder.connectSwitch(POLE_RESISTANCE, inLine, afterLine, on);
        neutralIn = builder.connectSwitch(POLE_RESISTANCE, inNeutral, afterNeutral, on);
        builtSetting = setting();
        float r = ratio();

        builder.couple(r, WINDING_RESISTANCE * r * r, outActive, outNeutral, afterLine, afterNeutral);
    }

    @Override
    public void initialize() {
        super.initialize();
        rebuildIfNeeded();
        applyBreaker();
    }

    private void rebuildIfNeeded() {
        if (electricBehaviour != null && builtSetting != setting()) {
            electricBehaviour.rebuildCircuit(false);
            applyBreaker();
        }
    }

    public static final double LIGHTNING_RADIUS = 40;

    private static final double TRIP_CHANCE = 0.3, FLICKER_CHANCE = 0.55;

    private int flickerTicks;

    private boolean dropped;

    public void lightningStrike(double distance, net.minecraft.util.RandomSource random) {
        if (breaker() != MainBreaker.ON || distance > LIGHTNING_RADIUS)
            return;
        lightningStrike(distance, random.nextDouble(), 20 + random.nextInt(30));
    }

    public void lightningStrike(double distance, double roll, int flickerLength) {
        if (breaker() != MainBreaker.ON || distance > LIGHTNING_RADIUS)
            return;
        double closeness = 1 - distance / LIGHTNING_RADIUS;
        if (roll < closeness * TRIP_CHANCE) {
            trip(true);
        } else if (roll < closeness * (TRIP_CHANCE + FLICKER_CHANCE)) {
            flickerTicks = flickerLength;
            dropped = true;
            applyBreaker();
        }
    }

    public boolean isFlickering() {
        return flickerTicks > 0;
    }

    private void flickerTick() {
        if (flickerTicks <= 0 || level == null)
            return;
        boolean was = dropped;
        if (--flickerTicks == 0 || breaker() != MainBreaker.ON) {
            flickerTicks = 0;
            dropped = false;
        } else if (level.random.nextFloat() < 0.3f) {
            dropped = !dropped;
        }
        if (dropped != was)
            applyBreaker();
    }

    private void applyBreaker() {
        boolean on = breaker() == MainBreaker.ON && !dropped;
        if (lineIn != null)
            lineIn.setState(on);
        if (neutralIn != null)
            neutralIn.setState(on);
    }

    public void flick(Player player) {
        MainBreaker before = breaker();
        MainBreaker after = switch (before) {
            case ON -> MainBreaker.OFF;
            case OFF -> MainBreaker.ON;
            case TRIPPED -> MainBreaker.OFF;
        };
        float load = amps;
        heat = 0;
        overVoltTicks = 0;
        overVoltTrip = false;
        if (after == MainBreaker.ON && inVolts / ratio() > WAY_OVER_VOLTS) {
            play(SwitchboardRegistry.MAIN_ON.get(), 0.9f, 0.85f);
            trip(true);
            player.displayClientMessage(Component.translatable("pgsparky.main_shutoff.message.over_voltage",
                    volts(inVolts), volts(settingVolts())).withStyle(ChatFormatting.RED), true);
            return;
        }
        setBreaker(after);
        player.displayClientMessage(Component.translatable(before == MainBreaker.TRIPPED
                ? "pgsparky.main_shutoff.message.reset" : "pgsparky.main_shutoff.message.breaker", breakerText(after)), true);
        play(after == MainBreaker.ON ? SwitchboardRegistry.MAIN_ON.get() : SwitchboardRegistry.MAIN_OFF.get(), 0.9f, 0.85f);
        if (before == MainBreaker.ON)
            sparks(load);
    }

    public void turnSelector(Player player) {
        if (breaker() == MainBreaker.ON) {
            player.displayClientMessage(Component.translatable("pgsparky.main_shutoff.message.selector_locked")
                    .withStyle(ChatFormatting.RED), true);
            play(SwitchboardRegistry.KNOB.get(), 0.3f, 0.6f);
            return;
        }
        setting = (setting() + 1) % INPUT_VOLTS.length;
        rebuildIfNeeded();
        updateState();
        player.displayClientMessage(Component.translatable("pgsparky.main_shutoff.message.selector",
                volts(settingVolts()).withStyle(ChatFormatting.GOLD)), true);
        play(SwitchboardRegistry.KNOB.get(), 0.5f, 0.75f);
        setChanged();
        sendData();
    }

    private void setBreaker(MainBreaker state) {
        breaker = state;
        if (state != MainBreaker.ON) {
            amps = 0;
            watts = 0;
        }
        applyBreaker();
        updateState();
        setChanged();
        sendData();
    }

    private void updateState() {
        if (level == null || level.isClientSide)
            return;
        for (BlockPos p : new BlockPos[]{worldPosition, worldPosition.below()}) {
            BlockState state = level.getBlockState(p);
            if (!state.is(DistributionRegistry.MAIN_SHUTOFF.get()))
                continue;
            BlockState next = state.setValue(MainShutoffBlock.BREAKER, breaker()).setValue(MainShutoffBlock.SETTING, setting());
            if (next != state)
                level.setBlock(p, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    public void electricalTick() {
        if (lineIn == null)
            return;
        flickerTick();
        inVolts = (float) Math.abs(inLine.getVoltage() - inNeutral.getVoltage());
        outVolts = (float) Math.abs(outActive.getVoltage() - outNeutral.getVoltage());
        if (breaker() == MainBreaker.ON) {
            if (lineIn.isConverged()) {
                double p = (inLine.getVoltage() - inNeutral.getVoltage()) * lineIn.current();
                if (Double.isFinite(p)) {
                    watts = (float) p;

                    double kWh = Math.abs(p) * 0.05 / 3_600_000.0;
                    if (p > 0)
                        importKWh += kWh;
                    else
                        exportKWh += kWh;
                }

                amps = (float) Math.abs(lineIn.current()) * ratio();
                heat = BreakerTrip.step(heat, amps, RATED_AMPS);
                if (BreakerTrip.isShort(amps, RATED_AMPS))

                    ShortCircuits.seen(level, outActive.getNetwork(), outVolts / OUTPUT_VOLTS, RATED_AMPS, () -> {
                        if (breaker() == MainBreaker.ON)
                            trip(false);
                    });
                else if (BreakerTrip.trips(heat))
                    trip(false);
            }
            if (breaker() == MainBreaker.ON) {
                if (outVolts > WAY_OVER_VOLTS)
                    overVoltTicks += 4;
                else if (outVolts > OVER_VOLTS)
                    overVoltTicks++;
                else
                    overVoltTicks = 0;
                if (overVoltTicks >= OVER_VOLT_TICKS)
                    trip(true);
            }
        } else {
            amps = 0;
            watts = 0;
            heat = BreakerTrip.cool(heat);
        }
        if (++syncTimer >= 10) {
            syncTimer = 0;
            boolean changed = Math.abs(amps - sentAmps) > Math.max(0.1f, sentAmps * 0.04f)
                    || Math.abs(inVolts - sentIn) > Math.max(1f, sentIn * 0.02f)
                    || Math.abs(outVolts - sentOut) > Math.max(1f, sentOut * 0.02f)
                    || Math.abs(watts - sentWatts) > Math.max(1f, Math.abs(sentWatts) * 0.02f)
                    || importKWh - sentImport >= 0.0001 || exportKWh - sentExport >= 0.0001;
            if (changed) {
                sentAmps = amps;
                sentIn = inVolts;
                sentOut = outVolts;
                sentWatts = watts;
                sentImport = importKWh;
                sentExport = exportKWh;
                sendData();
            }
            if (watts != 0)
                setChanged();
        }
    }

    private void trip(boolean overVoltage) {
        float load = amps;
        overVoltTrip = overVoltage;
        overVoltTicks = 0;
        heat = 0;
        setBreaker(MainBreaker.TRIPPED);
        play(SwitchboardRegistry.TRIP.get(), 0.9f, 0.7f);
        sparks(Math.max(load, overVoltage ? 40 : 0));
    }

    public void resetMeter(Player player) {
        importKWh = 0;
        exportKWh = 0;
        player.displayClientMessage(Component.translatable("pgsparky.main_shutoff.message.meter_reset")
                .withStyle(ChatFormatting.GOLD), true);
        setChanged();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || !level.isClientSide)
            return;
        if (manualHold > 0) {
            manualHold--;
        } else if (++screenTimer >= SCREEN_TICKS) {
            screenTimer = 0;
            screen = (screen + 1) % METER_SCREENS;
        }
        if (flashTicks > 0)
            flashTicks--;
        pulseJoules += Math.abs(watts) * 0.05;
        if (pulseJoules >= JOULES_PER_PULSE) {
            pulseJoules %= JOULES_PER_PULSE;
            flashTicks = 3;
        }
    }

    public void nextMeterScreen() {
        screen = (screen + 1) % METER_SCREENS;
        screenTimer = 0;
        manualHold = MANUAL_HOLD_TICKS;
    }

    public boolean meterLedLit() {
        return flashTicks > 0;
    }

    public String[] meterDisplay() {
        return switch (screen) {
            case 0 -> new String[]{"IMPORT kWh", String.format(Locale.ROOT, "%08.1f", Math.min(importKWh, 999999.9))};
            case 1 -> new String[]{"EXPORT kWh", String.format(Locale.ROOT, "%08.1f", Math.min(exportKWh, 999999.9))};
            case 2 -> new String[]{"POWER kW", String.format(Locale.ROOT, "%.3f", watts / 1000f)};
            case 3 -> new String[]{"SUPPLY V", String.format(Locale.ROOT, "%.0f V", inVolts)};
            default -> new String[]{"SUPPLY A", String.format(Locale.ROOT, "%.2f A", amps / ratio())};
        };
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(MainShutoffBlock.HORIZONTAL_FACING) ? state.getValue(MainShutoffBlock.HORIZONTAL_FACING) : Direction.NORTH;
    }

    private Vec3 breakerPoint() {
        Direction facing = facing();
        Vec3 centre = Vec3.atCenterOf(worldPosition).add(0, (MainShutoffBlock.HANDLE_Y - 8) / 16, 0);
        return centre.relative(facing, (8 - MainShutoffBlock.BREAKER_FRONT_Z) / 16);
    }

    private void sparks(float load) {
        if (!(level instanceof ServerLevel server) || load < 1f)
            return;
        Vec3 at = breakerPoint();
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4 + Math.min(16, (int) (load / 5f)),
                0.08, 0.08, 0.08, 0.12);
        if (load > 40f)
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.01);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (level == null || level.isClientSide)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v <= 0)
            return;
        Vec3 at = breakerPoint();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, v, pitch * (0.95f + level.random.nextFloat() * 0.1f));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.main_shutoff.";
        line(tooltip, 0, Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "goggles.input", volts(inVolts),
                volts(settingVolts()).withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY));
        if (inVolts > settingVolts() * 1.1f)
            line(tooltip, 2, Component.translatable(s + "goggles.input_high").withStyle(ChatFormatting.RED));
        else if (inVolts > 20f && inVolts < settingVolts() * 0.8f)
            line(tooltip, 2, Component.translatable(s + "goggles.input_low").withStyle(ChatFormatting.GOLD));
        line(tooltip, 1, Component.translatable(s + "goggles.output", volts(outVolts)).withStyle(ChatFormatting.GRAY));
        line(tooltip, 1, Component.translatable(s + "goggles.load", String.format(Locale.ROOT, "%.1f A", amps), RATED_AMPS)
                .withStyle(ChatFormatting.GRAY));
        MutableComponent state = breakerText(breaker());
        if (breaker() == MainBreaker.TRIPPED)
            state.append(" ").append(Component.translatable(overVoltTrip ? s + "goggles.over_voltage" : s + "goggles.overload")
                    .withStyle(ChatFormatting.RED));
        line(tooltip, 1, Component.translatable(s + "goggles.breaker", state).withStyle(ChatFormatting.GRAY));
        line(tooltip, 0, Component.translatable(s + "goggles.meter").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "goggles.import", kwh(importKWh)).withStyle(ChatFormatting.GRAY));
        line(tooltip, 1, Component.translatable(s + "goggles.export", kwh(exportKWh)).withStyle(ChatFormatting.GRAY));
        line(tooltip, 1, Component.translatable(s + "goggles.power", String.format(Locale.ROOT, "%.3f kW", watts / 1000f))
                .withStyle(ChatFormatting.GRAY));
        return true;
    }

    private static MutableComponent breakerText(MainBreaker state) {
        return Component.translatable("pgsparky.main_shutoff.breaker." + state.getSerializedName()).withStyle(switch (state) {
            case ON -> ChatFormatting.GREEN;
            case OFF -> ChatFormatting.DARK_GRAY;
            case TRIPPED -> ChatFormatting.RED;
        });
    }

    private static String kwh(double value) {
        return String.format(Locale.ROOT, "%.3f kWh", value);
    }

    private static MutableComponent volts(float v) {
        return Component.literal(String.format(Locale.ROOT, "%.0f V", v));
    }

    private static void line(List<Component> tooltip, int indent, Component text) {
        tooltip.add(Component.literal("    " + "  ".repeat(indent)).append(text));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Setting", setting());
        tag.putString("Breaker", breaker().getSerializedName());
        tag.putBoolean("OverVoltTrip", overVoltTrip);
        tag.putDouble("ImportKWh", importKWh);
        tag.putDouble("ExportKWh", exportKWh);
        if (clientPacket) {
            tag.putFloat("InV", inVolts);
            tag.putFloat("OutV", outVolts);
            tag.putFloat("Amps", amps);
            tag.putFloat("Watts", watts);
        } else if (heat > 0) {
            tag.putFloat("Heat", heat);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        setting = tag.getInt("Setting");
        breaker = MainBreaker.byName(tag.getString("Breaker"));
        overVoltTrip = tag.getBoolean("OverVoltTrip");
        importKWh = tag.getDouble("ImportKWh");
        exportKWh = tag.getDouble("ExportKWh");
        if (clientPacket) {
            inVolts = tag.getFloat("InV");
            outVolts = tag.getFloat("OutV");
            amps = tag.getFloat("Amps");
            watts = tag.getFloat("Watts");
        } else {
            heat = tag.getFloat("Heat");
            rebuildIfNeeded();
            applyBreaker();
        }
    }
}
