package au.pgsparky.switchboard;

import au.pgsparky.breaker.BreakerRatings;
import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.breaker.CircuitBreakerItem;
import au.pgsparky.config.SparkyConfig;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SwitchboardBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
    public static final int CIRCUITS = 3;
    public static final int EMERGENCY = 2;

    public static final float RATED_VOLTAGE = 120f;

    private static final float CONTACTOR_RESISTANCE = 0.01f;
    private static final float NEUTRAL_RESISTANCE = 0.01f;

    private static final int CONTACTOR_DELAY = 3;

    private FloatingNode supplyActive, supplyNeutral;
    private SwitchedWire[] contactors;

    private int lightsIndex;
    private boolean emergencyOff;

    private int contactorTimer;
    private int syncTimer;
    private float[] sentAmps;
    private float sentSupply;
    private List<ItemStack> legacyDrops;

    private float supplyVolts;
    private float[] amps;

    private float lightsAngle, prevLightsAngle, emergencyAngle, prevEmergencyAngle;
    private boolean anglesInitialised;

    public SwitchboardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, -1, 0);
    }

    private float[] amps() {
        if (amps == null)
            amps = new float[CIRCUITS];
        return amps;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(SwitchboardBlock.TERMINAL_COUNT);
        supplyActive = builder.terminalNode(0);
        supplyNeutral = builder.terminalNode(1);
        contactors = new SwitchedWire[CIRCUITS];
        for (int circuit = 0; circuit < CIRCUITS; circuit++) {
            contactors[circuit] = builder.connectSwitch(CONTACTOR_RESISTANCE, supplyActive,
                    builder.terminalNode(2 + 2 * circuit), shouldBeClosed(circuit));
            builder.connect(NEUTRAL_RESISTANCE, supplyNeutral, builder.terminalNode(3 + 2 * circuit));
        }
    }

    public LightsSetting lights() {
        return LightsSetting.byIndex(lightsIndex);
    }

    public boolean emergencyAuto() {
        return !emergencyOff;
    }

    private boolean shouldBeClosed(int circuit) {
        return circuit == EMERGENCY ? emergencyAuto() : lights().powers(circuit);
    }

    @Override
    public void initialize() {
        super.initialize();

        applyContactors(false);
    }

    private void applyContactors(boolean sound) {
        if (contactors == null)
            return;
        int pulledIn = 0, droppedOut = 0;
        for (int circuit = 0; circuit < CIRCUITS; circuit++) {
            var contactor = contactors[circuit];
            boolean closed = shouldBeClosed(circuit);
            if (contactor != null && contactor.getState() != closed) {
                contactor.setState(closed);
                if (closed) pulledIn++;
                else droppedOut++;
                if (!closed)
                    amps()[circuit] = 0;
            }
        }
        if (sound && level != null && !level.isClientSide) {
            if (pulledIn > 0)
                play(SwitchboardRegistry.CONTACTOR_ON.get(), 0.22f + 0.05f * pulledIn, 0.95f);
            if (droppedOut > 0)
                play(SwitchboardRegistry.CONTACTOR_OFF.get(), 0.2f + 0.05f * droppedOut, 1.0f);
        }
    }

    public void turn(SwitchboardControl which, boolean back, Player player) {
        boolean changed;
        Component message;
        if (which == SwitchboardControl.LIGHTS) {
            LightsSetting before = lights();
            LightsSetting after = back ? before.previous() : before.next();
            changed = after != before;
            lightsIndex = after.ordinal();
            message = Component.translatable("pgsparky.switchboard.message.lights",
                    Component.translatable("pgsparky.switchboard.lights." + after.id).withStyle(ChatFormatting.GOLD));
        } else {
            boolean before = emergencyAuto();
            boolean after = !back && !before;
            changed = after != before;
            emergencyOff = !after;
            message = Component.translatable("pgsparky.switchboard.message.emergency", onOff(after,
                    "pgsparky.switchboard.emergency.auto", "pgsparky.switchboard.emergency.off"));
        }
        player.displayClientMessage(message, true);
        if (!changed)
            return;
        play(SwitchboardRegistry.KNOB.get(), 0.4f, which == SwitchboardControl.LIGHTS ? 1.0f : 1.15f);
        contactorTimer = CONTACTOR_DELAY;
        setChanged();
        sendData();
    }

    private static MutableComponent onOff(boolean on, String onKey, String offKey) {
        return Component.translatable(on ? onKey : offKey).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    @Override
    public void electricalTick() {
        if (contactors == null)
            return;
        if (contactorTimer > 0 && --contactorTimer == 0)
            applyContactors(true);

        float[] a = amps();
        for (int circuit = 0; circuit < CIRCUITS; circuit++) {
            var contactor = contactors[circuit];
            if (contactor == null || !contactor.getState()) {
                a[circuit] = 0;
                continue;
            }
            if (contactor.isConverged())
                a[circuit] = (float) Math.abs(contactor.current());
        }
        supplyVolts = (float) Math.abs(supplyActive.getVoltage() - supplyNeutral.getVoltage());

        if (++syncTimer >= 10) {
            syncTimer = 0;
            if (readingsChanged())
                sendData();
        }
    }

    private boolean readingsChanged() {
        if (sentAmps == null)
            sentAmps = new float[CIRCUITS];
        boolean changed = Math.abs(supplyVolts - sentSupply) > Math.max(1f, sentSupply * 0.03f);
        float[] a = amps();
        for (int i = 0; i < CIRCUITS; i++)
            changed |= Math.abs(a[i] - sentAmps[i]) > Math.max(0.05f, sentAmps[i] * 0.05f);
        if (changed) {
            sentSupply = supplyVolts;
            System.arraycopy(a, 0, sentAmps, 0, CIRCUITS);
        }
        return changed;
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        if (level == null || level.isClientSide)
            return;
        float v = volume * (float) SparkyConfig.get(SparkyConfig.SERVER.effectsVolume);
        if (v <= 0)
            return;
        level.playSound(null, worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5, sound,
                SoundSource.BLOCKS, v, pitch * (0.95f + level.random.nextFloat() * 0.1f));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (!level.isClientSide) {
            if (legacyDrops != null && !legacyDrops.isEmpty()) {
                BlockPos at = worldPosition.below();
                for (ItemStack stack : legacyDrops)
                    Block.popResource(level, at, stack);
                legacyDrops.clear();
                setChanged();
            }
            return;
        }
        float lightsTarget = lights().knobAngle();
        float emergencyTarget = emergencyAuto() ? 45f : -45f;
        if (!anglesInitialised) {
            lightsAngle = prevLightsAngle = lightsTarget;
            emergencyAngle = prevEmergencyAngle = emergencyTarget;
            anglesInitialised = true;
        }
        prevLightsAngle = lightsAngle;
        prevEmergencyAngle = emergencyAngle;

        lightsAngle += (lightsTarget - lightsAngle) * 0.6f;
        emergencyAngle += (emergencyTarget - emergencyAngle) * 0.6f;
    }

    public float lightsKnobAngle(float partialTicks) {
        return Mth.lerp(partialTicks, prevLightsAngle, lightsAngle);
    }

    public float emergencyKnobAngle(float partialTicks) {
        return Mth.lerp(partialTicks, prevEmergencyAngle, emergencyAngle);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.switchboard.";
        line(tooltip, 0, Component.translatable(s + "goggles.header").withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "goggles.supply", volts(supplyVolts)).withStyle(ChatFormatting.GRAY));
        if (supplyVolts > RATED_VOLTAGE * 1.2f)
            line(tooltip, 1, Component.translatable(s + "goggles.over_voltage").withStyle(ChatFormatting.RED));
        line(tooltip, 1, Component.translatable(s + "goggles.lights",
                Component.translatable(s + "lights." + lights().id).withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY));
        for (int circuit = 0; circuit < EMERGENCY; circuit++)
            line(tooltip, 2, circuitLine(s + "circuit." + SwitchboardBlock.TERMINAL_GROUPS[circuit + 1], circuit));
        line(tooltip, 1, Component.translatable(s + "goggles.emergency",
                onOff(emergencyAuto(), s + "emergency.auto", s + "emergency.off")).withStyle(ChatFormatting.GRAY));
        line(tooltip, 2, circuitLine(s + "circuit.emergency", EMERGENCY));
        return true;
    }

    private MutableComponent circuitLine(String nameKey, int circuit) {
        MutableComponent state = shouldBeClosed(circuit)
                ? Component.translatable("pgsparky.switchboard.state.on", ampsText(amps()[circuit])).withStyle(ChatFormatting.AQUA)
                : Component.translatable("pgsparky.switchboard.state.off").withStyle(ChatFormatting.DARK_GRAY);
        return Component.translatable(nameKey).withStyle(ChatFormatting.GRAY).append(" ").append(state);
    }

    private static void line(List<Component> tooltip, int indent, Component text) {
        tooltip.add(Component.literal("    " + "  ".repeat(indent)).append(text));
    }

    private static String volts(float v) {
        return String.format(Locale.ROOT, "%.0f V", v);
    }

    private static String ampsText(float a) {
        return String.format(Locale.ROOT, a < 10 ? "%.2f A" : "%.1f A", a);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Lights", lightsIndex);
        tag.putBoolean("EmergencyOff", emergencyOff);
        if (clientPacket) {
            tag.putFloat("SupplyV", supplyVolts);
            float[] a = amps();
            for (int i = 0; i < CIRCUITS; i++)
                tag.putFloat("I" + i, a[i]);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        lightsIndex = LightsSetting.byIndex(tag.getInt("Lights")).ordinal();
        emergencyOff = tag.getBoolean("EmergencyOff");
        if (clientPacket) {
            supplyVolts = tag.getFloat("SupplyV");
            float[] a = amps();
            for (int i = 0; i < CIRCUITS; i++)
                a[i] = tag.getFloat("I" + i);
        } else if (tag.contains("BreakerRatings")) {
            legacyDrops = new ArrayList<>();
            for (int rating : tag.getIntArray("BreakerRatings"))
                if (rating > 0)
                    legacyDrops.add(CircuitBreakerItem.of(BreakerRatings.clamp(rating)));
            if (tag.getBoolean("Rcd") || (tag.getInt("Modules") & (1 << 5)) != 0)
                legacyDrops.add(new ItemStack(BreakerRegistry.RCD.get()));
        }
    }
}
