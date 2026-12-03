package au.pgsparky.fan;

import au.pgsparky.sound.HumTracker;
import au.pgsparky.sound.IHummingFixture;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import java.util.List;
import java.util.Locale;

public class ExhaustFanBlockEntity extends ElectricBlockEntity implements IHummingFixture, IHaveGoggleInformation {
    private static final float STALL_VOLTS = 60f;

    private static final float[] DEGREES_PER_TICK = {0, 420f, 330f, 240f};

    private static final float[] SPIN_UP = {0, 0.09f, 0.07f, 0.05f};
    private static final float[] RUN_DOWN = {0, 0.03f, 0.022f, 0.016f};
    private static final int LOAD_GRACE_TICKS = 60;

    private ElectricWire load;

    private double volts;
    private float sentDrive;
    private int syncTimer;
    private int graceTicks;
    private boolean noDrop;

    private float drive;
    private boolean driveKnown;

    private float speed, prevSpeed;
    private float angle, prevAngle;

    public ExhaustFanBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int size() {
        BlockState state = getBlockState();
        return state.hasProperty(ExhaustFanBlock.SIZE) ? state.getValue(ExhaustFanBlock.SIZE) : 1;
    }

    private double ratedResistance() {
        return ExhaustFanBlock.RATED_VOLTAGE * ExhaustFanBlock.RATED_VOLTAGE / ExhaustFanBlock.RATED_POWER[size()];
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        load = builder.connect((float) ratedResistance(), builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2, 0, 2);
    }

    void dropNothing() {
        noDrop = true;
    }

    boolean dropsItself() {
        return !noDrop;
    }

    @Override
    public void electricalTick() {
        super.electricalTick();
        if (level == null || level.isClientSide || load == null)
            return;

        double rated = ratedResistance();
        if (Math.abs(load.getResistance() - rated) > 1e-3)
            load.setResistance(rated);

        double v = volts;
        if (load.isConverged())
            v = Math.abs(load.potentialDifference());
        else if (load.getNetwork() == null)
            v = 0;
        if (!Double.isFinite(v))
            v = 0;
        if (graceTicks > 0) {
            graceTicks--;

            if (v == 0)
                v = volts;
        }
        volts = v;
        drive = (float) Mth.clamp((v - STALL_VOLTS) / (ExhaustFanBlock.RATED_VOLTAGE - STALL_VOLTS), 0, 1.2);

        if (++syncTimer >= 5) {
            syncTimer = 0;
            if (Math.abs(drive - sentDrive) > 0.03f || (drive == 0) != (sentDrive == 0)) {
                sentDrive = drive;
                sendData();
            }
        }
    }

    public boolean running() {
        return drive > 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || !level.isClientSide)
            return;
        int size = size();
        prevSpeed = speed;
        prevAngle = angle;
        float rate = drive > speed ? SPIN_UP[size] : RUN_DOWN[size];
        speed += (drive - speed) * rate;
        if (Math.abs(drive - speed) < 0.002f)
            speed = drive;
        angle += speed * DEGREES_PER_TICK[size];
        if (angle >= 360f) {
            float turns = (float) Math.floor(angle / 360f) * 360f;
            angle -= turns;
            prevAngle -= turns;
        }
        HumTracker.update(this, isHumming());
    }

    public float angle(float partialTicks) {
        return Mth.lerp(partialTicks, prevAngle, angle);
    }

    public float speed(float partialTicks) {
        return Mth.lerp(partialTicks, prevSpeed, speed);
    }

    public float degreesPerTick(float partialTicks) {
        return speed(partialTicks) * DEGREES_PER_TICK[size()];
    }

    @Override
    public boolean isHumming() {
        return speed > 0.02f && !isRemoved();
    }

    @Override
    public float humPitch() {
        float base = switch (size()) {
            case 2 -> 0.86f;
            case 3 -> 0.74f;
            default -> 1.0f;
        };
        return base * (0.55f + 0.45f * Math.min(speed, 1.2f));
    }

    @Override
    public boolean dynamicPitch() {
        return true;
    }

    @Override
    public SoundEvent humSound() {
        return FanRegistry.WHIR.get();
    }

    @Override
    public float humGain() {
        return (5f + 2.5f * (size() - 1)) * speed;
    }

    @Override
    public @Nullable Vec3 humCentre() {
        BlockState state = getBlockState();
        if (!state.hasProperty(ExhaustFanBlock.SIZE))
            return null;
        int size = size();
        double half = size / 2.0;
        BlockPos origin = ExhaustFanBlock.origin(state, worldPosition);
        double y = state.getValue(ExhaustFanBlock.IN_TILE) ? 0.1 : 0.7;
        return new Vec3(origin.getX() + half, origin.getY() + y, origin.getZ() + half);
    }

    @Override
    public void remove() {
        if (level != null && level.isClientSide)
            HumTracker.update(this, false);
        super.remove();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        String s = "pgsparky.exhaust_fan.goggles.";
        int size = size();
        line(tooltip, 0, Component.translatable(s + "header", size, size).withStyle(ChatFormatting.WHITE));
        line(tooltip, 1, Component.translatable(s + "supply", String.format(Locale.ROOT, "%.0f V", volts))
                .withStyle(ChatFormatting.GRAY));
        Component state;
        if (drive <= 0)
            state = Component.translatable(s + "stopped").withStyle(ChatFormatting.DARK_GRAY);
        else
            state = Component.translatable(s + "running", String.format(Locale.ROOT, "%.0f%%", Math.min(drive, 1.2f) * 100),
                    String.format(Locale.ROOT, "%.0f W", volts * volts / ratedResistance())).withStyle(ChatFormatting.AQUA);
        line(tooltip, 1, Component.translatable(s + "state").withStyle(ChatFormatting.GRAY).append(" ").append(state));
        return true;
    }

    private static void line(List<Component> tooltip, int indent, Component text) {
        tooltip.add(Component.literal("    " + "  ".repeat(indent)).append(text));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Drive", drive);
        if (clientPacket)
            tag.putFloat("Volts", (float) volts);
        else if (volts > 0)
            tag.putFloat("Volts", (float) volts);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        drive = tag.getFloat("Drive");
        volts = tag.getFloat("Volts");
        if (clientPacket) {
            if (!driveKnown)
                speed = prevSpeed = drive;
            driveKnown = true;
        } else if (volts > 0) {
            sentDrive = drive;
            graceTicks = LOAD_GRACE_TICKS;
        }
    }
}
