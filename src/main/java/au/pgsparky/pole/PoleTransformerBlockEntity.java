package au.pgsparky.pole;

import au.pgsparky.config.SparkyConfig;
import au.pgsparky.switchboard.SwitchboardRegistry;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import java.util.List;
import java.util.Locale;

public class PoleTransformerBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public static final float SECONDARY_VOLTS = 120f;

    public static final float[] LINE_VOLTS = {240f, 480f, 1000f};

    public static final float RATED_POWER = 200f;

    private static final float WINDING_RESISTANCE = 2.16f;

    private ElectricWire winding;
    private FloatingNode line, lineNeutral, activeOut, neutralOut;
    private int builtTap;

    private int tap;

    private float lineVolts, outVolts, amps;
    private int syncTimer;
    private float sentLine, sentOut, sentAmps;

    public PoleTransformerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public @Nullable ThermalBehaviour specifyThermalBehaviour() {
        return ThermalBehaviour.forMaxPower(this, 0.5f, 11.25f);
    }

    public int tap() {
        return Math.max(0, Math.min(LINE_VOLTS.length - 1, tap));
    }

    private float ratio() {
        return LINE_VOLTS[tap()] / SECONDARY_VOLTS;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(4);
        line = builder.terminalNode(PoleTransformerBlock.LINE);
        lineNeutral = builder.terminalNode(PoleTransformerBlock.LINE_NEUTRAL);
        activeOut = builder.terminalNode(PoleTransformerBlock.ACTIVE_OUT);
        neutralOut = builder.terminalNode(PoleTransformerBlock.NEUTRAL_OUT);
        FloatingNode inside = builder.addInternalNode();
        winding = builder.connect(WINDING_RESISTANCE, inside, activeOut);
        builtTap = tap();
        float r = ratio();

        builder.couple(r, 0.002f * r * r, inside, neutralOut, line, lineNeutral);
    }

    @Override
    public void initialize() {
        super.initialize();
        rebuildIfNeeded();
    }

    private void rebuildIfNeeded() {
        if (electricBehaviour != null && builtTap != tap())
            electricBehaviour.rebuildCircuit(false);
    }

    public void cycleTap(Player player) {
        tap = (tap() + 1) % LINE_VOLTS.length;
        rebuildIfNeeded();
        player.displayClientMessage(Component.translatable("pgsparky.pole_transformer.message.tap",
                volts(LINE_VOLTS[tap()]).withStyle(ChatFormatting.GOLD)), true);
        float v = 0.5f * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (level != null && v > 0)
            level.playSound(null, worldPosition, SwitchboardRegistry.KNOB.get(), SoundSource.BLOCKS, v, 0.7f);
        setChanged();
        sendData();
    }

    @Override
    public void electricalTick() {
        if (winding == null)
            return;
        applyPower(winding);
        lineVolts = (float) Math.abs(line.getVoltage() - lineNeutral.getVoltage());
        outVolts = (float) Math.abs(activeOut.getVoltage() - neutralOut.getVoltage());
        if (winding.isConverged())
            amps = (float) Math.abs(winding.current());
        if (++syncTimer >= 10) {
            syncTimer = 0;
            if (Math.abs(lineVolts - sentLine) > Math.max(1f, sentLine * 0.02f)
                    || Math.abs(outVolts - sentOut) > Math.max(0.5f, sentOut * 0.02f)
                    || Math.abs(amps - sentAmps) > Math.max(0.01f, sentAmps * 0.04f)) {
                sentLine = lineVolts;
                sentOut = outVolts;
                sentAmps = amps;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.pole_transformer.";
        line(tooltip, 0, Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "goggles.tap", volts(LINE_VOLTS[tap()]).withStyle(ChatFormatting.GOLD))
                .withStyle(ChatFormatting.GRAY));
        line(tooltip, 1, Component.translatable(s + "goggles.line", volts(lineVolts)).withStyle(ChatFormatting.GRAY));
        if (lineVolts > LINE_VOLTS[tap()] * 1.15f)
            line(tooltip, 2, Component.translatable(s + "goggles.line_high").withStyle(ChatFormatting.RED));
        line(tooltip, 1, Component.translatable(s + "goggles.out", volts(outVolts),
                String.format(Locale.ROOT, "%.2f A", amps)).withStyle(ChatFormatting.GRAY));
        return true;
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
        tag.putInt("Tap", tap());
        if (clientPacket) {
            tag.putFloat("LineV", lineVolts);
            tag.putFloat("OutV", outVolts);
            tag.putFloat("Amps", amps);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        tap = tag.getInt("Tap");
        if (clientPacket) {
            lineVolts = tag.getFloat("LineV");
            outVolts = tag.getFloat("OutV");
            amps = tag.getFloat("Amps");
        } else {
            rebuildIfNeeded();
        }
    }
}
