package au.pgsparky.meter;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import java.util.List;
import java.util.Locale;

public class SmartMeterBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    private static final float LINE_RESISTANCE = 0.002f;

    private static final double JOULES_PER_PULSE = 3600;
    private static final int SCREENS = 5;
    private static final int SCREEN_TICKS = 60;
    private static final int MANUAL_HOLD_TICKS = 200;

    private FloatingNode activeIn, neutralIn;
    private ElectricWire activeLine;

    private double importKWh, exportKWh;

    private float volts, amps, watts;

    private int syncTimer;
    private float sentWatts, sentVolts;
    private double sentImport, sentExport;

    private int screen, screenTimer, manualHold;
    private double pulseJoules;
    private int flashTicks;

    public SmartMeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        activeIn = builder.terminalNode(SmartMeterBlock.ACTIVE_IN);
        neutralIn = builder.terminalNode(SmartMeterBlock.NEUTRAL_IN);
        activeLine = builder.connect(LINE_RESISTANCE, activeIn, builder.terminalNode(SmartMeterBlock.ACTIVE_OUT));
        builder.connect(LINE_RESISTANCE, neutralIn, builder.terminalNode(SmartMeterBlock.NEUTRAL_OUT));
    }

    @Override
    public void electricalTick() {
        if (activeLine == null || level == null || level.isClientSide)
            return;
        if (!activeLine.isConverged())
            return;
        double v = activeIn.getVoltage() - neutralIn.getVoltage();
        double i = activeLine.current();
        double p = v * i;
        if (!Double.isFinite(p))
            return;
        volts = (float) Math.abs(v);
        amps = (float) Math.abs(i);
        watts = (float) p;

        double kWh = Math.abs(p) * 0.05 / 3_600_000.0;
        if (p > 0)
            importKWh += kWh;
        else
            exportKWh += kWh;

        if (++syncTimer >= 10) {
            syncTimer = 0;
            boolean changed = Math.abs(watts - sentWatts) > Math.max(0.5f, Math.abs(sentWatts) * 0.02f)
                    || Math.abs(volts - sentVolts) > 1f
                    || importKWh - sentImport >= 0.0001 || exportKWh - sentExport >= 0.0001;
            if (changed) {
                sentWatts = watts;
                sentVolts = volts;
                sentImport = importKWh;
                sentExport = exportKWh;
                sendData();
            }
            setChanged();
        }
    }

    public void reset(Player player) {
        importKWh = 0;
        exportKWh = 0;
        player.displayClientMessage(Component.translatable("pgsparky.smart_meter.message.reset").withStyle(ChatFormatting.GOLD), true);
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
            screen = (screen + 1) % SCREENS;
        }
        if (flashTicks > 0)
            flashTicks--;
        pulseJoules += Math.abs(watts) * 0.05;
        if (pulseJoules >= JOULES_PER_PULSE) {
            pulseJoules %= JOULES_PER_PULSE;
            flashTicks = 3;
        }
    }

    public void nextScreen() {
        screen = (screen + 1) % SCREENS;
        screenTimer = 0;
        manualHold = MANUAL_HOLD_TICKS;
    }

    public boolean ledLit() {
        return flashTicks > 0;
    }

    public String[] display() {
        return switch (screen) {
            case 0 -> new String[]{"IMPORT kWh", String.format(Locale.ROOT, "%08.1f", Math.min(importKWh, 999999.9))};
            case 1 -> new String[]{"EXPORT kWh", String.format(Locale.ROOT, "%08.1f", Math.min(exportKWh, 999999.9))};
            case 2 -> new String[]{"POWER kW", String.format(Locale.ROOT, "%.3f", watts / 1000f)};
            case 3 -> new String[]{"VOLTS", String.format(Locale.ROOT, "%.1f V", volts)};
            default -> new String[]{"AMPS", String.format(Locale.ROOT, "%.2f A", amps)};
        };
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.smart_meter.goggles.";
        tooltip.add(Component.literal("    ").append(Component.translatable(s + "header").withStyle(ChatFormatting.WHITE)));
        line(tooltip, Component.translatable(s + "import", kwh(importKWh)));
        line(tooltip, Component.translatable(s + "export", kwh(exportKWh)));
        line(tooltip, Component.translatable(s + "power", String.format(Locale.ROOT, "%.3f kW", watts / 1000f)));
        line(tooltip, Component.translatable(s + "supply", String.format(Locale.ROOT, "%.1f V", volts),
                String.format(Locale.ROOT, "%.2f A", amps)));
        return true;
    }

    private static void line(List<Component> tooltip, Component text) {
        tooltip.add(Component.literal("      ").append(text.copy().withStyle(ChatFormatting.GRAY)));
    }

    private static String kwh(double value) {
        return String.format(Locale.ROOT, "%.3f kWh", value);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("ImportKWh", importKWh);
        tag.putDouble("ExportKWh", exportKWh);
        if (clientPacket) {
            tag.putFloat("Volts", volts);
            tag.putFloat("Amps", amps);
            tag.putFloat("Watts", watts);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        importKWh = tag.getDouble("ImportKWh");
        exportKWh = tag.getDouble("ExportKWh");
        if (clientPacket) {
            volts = tag.getFloat("Volts");
            amps = tag.getFloat("Amps");
            watts = tag.getFloat("Watts");
        }
    }
}
