package au.pgsparky.audio.client.engine;

import au.pgsparky.audio.audio.Overdrive;
import au.pgsparky.audio.audio.SpeakerAcoustics;
import au.pgsparky.audio.audio.SpeakerVoicing;
import au.pgsparky.audio.audio.StereoProcessor;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.EXTEfx;
import org.lwjgl.openal.SOFTSourceLatency;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.DoubleBuffer;
import java.util.ArrayDeque;
import java.util.Objects;

final class AudioEmitter {
    private static final int BUFFERS = 5;
    private static final double BUFFER_SECONDS = 0.04;
    private static final double JUMP_SECONDS = 0.2;

    private static final double DEADBAND_SECONDS = 0.002;
    private static final float MAX_NUDGE = 0.005f;
    private static final double NUDGE_PER_SECOND_OF_ERROR = 0.6;

    EmitterSpec spec;
    final AudioPlayer player;
    private final int source;
    private final int[] buffers = new int[BUFFERS];
    private final ArrayDeque<Integer> free = new ArrayDeque<>();
    private final ArrayDeque<Integer> queuedFrames = new ArrayDeque<>();
    private final DoubleBuffer latency = BufferUtils.createDoubleBuffer(2);
    private StereoProcessor stereo;
    private SpeakerVoicing voicing;
    private ByteBuffer in;
    private ByteBuffer out;
    private int bufferFrames;
    private boolean started;
    private long cursor;
    private long baseFrame;
    private double smoothedError;
    private double lastPosition = Double.NaN;
    private Vec3 appliedPosition;
    private Vec3 appliedDirection;
    private float appliedGain = -1;
    private boolean paused;
    float pitch = 1f;

    AudioEmitter(EmitterSpec spec, AudioPlayer player) {
        this.spec = spec;
        this.player = player;
        this.source = AL10.alGenSources();
        AL10.alGenBuffers(buffers);
        for (int buffer : buffers)
            free.add(buffer);

        AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0f);
        AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_FALSE);
        AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_FALSE);
        AL10.alSourcef(source, AL10.AL_GAIN, 0f);
    }

    int source() {
        return source;
    }

    double position() {
        return lastPosition;
    }

    boolean isPlaying() {
        return started;
    }

    void update(long now, boolean enginePaused) {
        applySpec();
        if (!player.isReady())
            return;
        if (stereo == null) {
            int rate = player.rate();
            stereo = new StereoProcessor(spec.role(), player.channels(), rate);
            voicing = new SpeakerVoicing(spec.acoustics(), rate, 1);
            bufferFrames = (int) (rate * BUFFER_SECONDS);
            in = BufferUtils.createByteBuffer(bufferFrames * player.channels() * 2).order(ByteOrder.LITTLE_ENDIAN);
            out = BufferUtils.createByteBuffer(bufferFrames * 2).order(ByteOrder.LITTLE_ENDIAN);
        }
        if (enginePaused != paused) {
            paused = enginePaused;
            if (paused)
                AL10.alSourcePause(source);
            else if (started)
                AL10.alSourcePlay(source);
        }
        if (paused)
            return;

        long target = player.clockFrame(now);
        if (!started) {
            if (target < 0)
                return;
            if (player.available(target) < bufferFrames && !player.finishedAt(target))
                return;
            cursor = target;
            baseFrame = target;
            GridAudioEngine.lastStartSeconds = target / (double) player.rate();
            smoothedError = 0;
            AL10.alSourcef(source, AL10.AL_PITCH, 1f);
            fill();
            if (!queuedFrames.isEmpty()) {
                AL10.alSourcePlay(source);
                started = true;
            }
            return;
        }

        reclaim();
        double position = baseFrame + offsetFrames();
        lastPosition = position;
        double error = position - target;
        int rate = player.rate();
        if (Math.abs(error) > JUMP_SECONDS * rate) {
            restart();
            return;
        }

        smoothedError += (error - smoothedError) * 0.05;
        double errorSeconds = smoothedError / rate;
        float pitch = Math.abs(errorSeconds) < DEADBAND_SECONDS ? 1f
                : 1f - (float) Math.max(-MAX_NUDGE, Math.min(MAX_NUDGE, errorSeconds * NUDGE_PER_SECOND_OF_ERROR));
        AL10.alSourcef(source, AL10.AL_PITCH, pitch);
        this.pitch = pitch;

        fill();
        if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING && !queuedFrames.isEmpty())
            AL10.alSourcePlay(source);
    }

    boolean finished() {
        return started && queuedFrames.isEmpty() && player.finishedAt(cursor);
    }

    private double offsetFrames() {
        if (AL.getCapabilities().AL_SOFT_source_latency) {
            SOFTSourceLatency.alGetSourcedvSOFT(source, SOFTSourceLatency.AL_SEC_OFFSET_LATENCY_SOFT, latency);
            return latency.get(0) * player.rate();
        }
        return AL10.alGetSourcei(source, AL11.AL_SAMPLE_OFFSET);
    }

    private void fill() {
        while (!free.isEmpty()) {
            int frames = Math.min(bufferFrames, player.available(cursor));
            if (frames <= 0)
                return;
            in.clear();
            player.copy(cursor, frames, in);
            in.flip();
            out.clear();
            stereo.process(in, ByteOrder.LITTLE_ENDIAN, out);
            out.flip();

            if (spec.ampClip() > 1.01f)
                Overdrive.applyAmpClip(out, spec.ampClip());
            voicing.processPcm16(out, ByteOrder.LITTLE_ENDIAN);
            if (spec.drive() > 1.01f)
                Overdrive.apply(out, spec.drive());
            int buffer = free.poll();
            AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, out, player.rate());
            AL10.alSourceQueueBuffers(source, buffer);
            queuedFrames.add(frames);
            cursor += frames;
        }
    }

    private void reclaim() {
        int processed = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
        for (int i = 0; i < processed && !queuedFrames.isEmpty(); i++) {
            free.add(AL10.alSourceUnqueueBuffers(source));
            baseFrame += queuedFrames.poll();
        }
    }

    private void restart() {
        AL10.alSourceStop(source);
        int queued = AL10.alGetSourcei(source, AL10.AL_BUFFERS_QUEUED);
        for (int i = 0; i < queued; i++)
            free.add(AL10.alSourceUnqueueBuffers(source));
        queuedFrames.clear();
        started = false;
        lastPosition = Double.NaN;
    }

    private void applySpec() {
        if (!spec.position().equals(appliedPosition)) {
            appliedPosition = spec.position();
            AL10.alSource3f(source, AL10.AL_POSITION, (float) appliedPosition.x, (float) appliedPosition.y, (float) appliedPosition.z);
        }
        if (!Objects.equals(spec.direction(), appliedDirection) || appliedGain < 0)
            applyCone(spec.direction(), spec.acoustics());
        if (Math.abs(spec.gain() - appliedGain) > 1e-4f) {
            appliedGain = spec.gain();
            AL10.alSourcef(source, AL10.AL_GAIN, appliedGain);
        }
    }

    private void applyCone(Vec3 direction, SpeakerAcoustics a) {
        appliedDirection = direction;
        boolean directional = direction != null && !a.omnidirectional();
        Vec3 d = directional ? direction.normalize() : Vec3.ZERO;
        AL10.alSource3f(source, AL10.AL_DIRECTION, (float) d.x, (float) d.y, (float) d.z);
        AL10.alSourcef(source, AL10.AL_CONE_INNER_ANGLE, directional ? a.coneInner() : 360f);
        AL10.alSourcef(source, AL10.AL_CONE_OUTER_ANGLE, directional ? a.coneOuter() : 360f);
        AL10.alSourcef(source, AL10.AL_CONE_OUTER_GAIN, directional ? a.outerGain() : 1f);
        AL10.alSourcef(source, EXTEfx.AL_CONE_OUTER_GAINHF, directional ? a.outerGainHf() : 1f);
        AL10.alGetError();
        GridAudioEngine.lastConeInner = AL10.alGetSourcef(source, AL10.AL_CONE_INNER_ANGLE);
    }

    private volatile boolean deleted;

    boolean isDeleted() {
        return deleted;
    }

    void delete() {
        deleted = true;
        AL10.alSourceStop(source);
        AL10.alSourcei(source, AL10.AL_BUFFER, 0);
        AL10.alDeleteSources(source);
        AL10.alDeleteBuffers(buffers);
        AL10.alGetError();
    }
}
