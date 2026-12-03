package au.pgsparky.audio.content;

import au.pgsparky.audio.audio.SpeakerAcoustics;
import au.pgsparky.audio.audio.StereoRole;
import au.pgsparky.audio.client.ClientSpeakers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import java.util.Objects;

public abstract class SpeakerBlockEntity extends ElectricBlockEntity {
    private static final float MIN_LEVEL = 0.05f;

    private static final float MAX_DRIVE = 2.5f;

    private ElectricWire coil;
    @Nullable private AudioProgram incoming;
    private long holdUntil;
    private float incomingGain;
    private StereoRole incomingRole = StereoRole.MONO;
    private float incomingClip = 1f;
    private float ampClip = 1f;

    @Nullable private ResourceLocation sound;
    private int session;
    private float signal;
    private StereoRole stereoRole = StereoRole.MONO;
    private long programStart = AudioProgram.NO_START_TIME;

    protected SpeakerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract float ohms();

    protected abstract float nominalVolts();

    public abstract SpeakerAcoustics acoustics();

    public double listenRange() {
        return acoustics().range();
    }

    public abstract Vec3 soundPosition();

    @Nullable
    public Vec3 soundDirection() {
        return null;
    }

    public boolean isSubwoofer() {
        return false;
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        coil = builder.connect(ohms(), builder.terminalNode(0), builder.terminalNode(1));
    }

    public void receiveProgram(AudioProgram program, long until, float gain) {
        receiveProgram(program, until, gain, StereoRole.MONO);
    }

    public void receiveProgram(AudioProgram program, long until, float gain, StereoRole role) {
        incoming = program;
        holdUntil = until;
        incomingGain = gain;
        incomingRole = role;
    }

    public void setAmpClip(float clip) {
        incomingClip = Math.max(1f, clip);
    }

    public float ampClip() {
        return ampClip;
    }

    public void clearProgram() {
        incoming = null;
    }

    public float lineLevel() {
        if (coil == null)
            return 0f;
        float line = (float) Math.min(1.0, Math.abs(coil.potentialDifference()) / nominalVolts());
        return line >= MIN_LEVEL ? line : 0f;
    }

    @Override
    public void electricalTick() {
        if (coil == null || level == null)
            return;

        float line = lineLevel();
        boolean live = incoming != null && level.getGameTime() <= holdUntil && line > 0f && incomingGain > 0f;

        ResourceLocation newSound = live ? incoming.sound() : null;
        int newSession = live ? incoming.session() : session;

        float newSignal = live ? Math.min(MAX_DRIVE, line * incomingGain) : 0f;
        StereoRole newRole = live ? incomingRole : stereoRole;
        long newStart = live ? incoming.startTime() : programStart;
        float newClip = live ? incomingClip : 1f;
        if (!Objects.equals(newSound, sound) || newSession != session || newRole != stereoRole
                || newStart != programStart || Math.abs(newSignal - signal) > 0.01f || Math.abs(newClip - ampClip) > 0.05f) {
            programStart = newStart;
            ampClip = newClip;
            sound = newSound;
            session = newSession;
            signal = newSignal;
            stereoRole = newRole;
            notifyUpdate();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide && FMLEnvironment.dist == Dist.CLIENT)
            ClientSpeakers.track(this);
    }

    @Nullable
    public ResourceLocation sound() {
        return sound;
    }

    public long programStart() {
        return programStart;
    }

    public int session() {
        return session;
    }

    public float signal() {
        return signal;
    }

    public StereoRole stereoRole() {
        return stereoRole;
    }

    public float volumeAt(double distance) {
        return signal * acoustics().gainAt(distance);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            if (sound != null)
                tag.putString("Sound", sound.toString());
            tag.putInt("Session", session);
            tag.putFloat("Signal", signal);
            tag.putByte("Role", (byte) stereoRole.ordinal());
            tag.putLong("ProgramStart", programStart);
            tag.putFloat("AmpClip", ampClip);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            sound = tag.contains("Sound") ? ResourceLocation.tryParse(tag.getString("Sound")) : null;
            session = tag.getInt("Session");
            signal = tag.getFloat("Signal");
            stereoRole = StereoRole.byId(tag.getByte("Role"));
            programStart = tag.getLong("ProgramStart");
            ampClip = tag.contains("AmpClip") ? Math.max(1f, tag.getFloat("AmpClip")) : 1f;
        }
    }
}
