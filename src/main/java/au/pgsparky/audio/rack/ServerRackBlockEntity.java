package au.pgsparky.audio.rack;

import au.pgsparky.audio.client.ClientSpeakers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import au.pgsparky.audio.audio.StereoRole;
import au.pgsparky.audio.content.AudioFeed;
import au.pgsparky.audio.content.AudioLines;
import au.pgsparky.audio.content.AudioProgram;
import au.pgsparky.audio.content.AudioSource;
import au.pgsparky.audio.content.ModContent;
import au.pgsparky.audio.content.SignalPatch;
import au.pgsparky.audio.content.SpeakerBlockEntity;
import au.pgsparky.audio.content.SpeakerLine;
import au.pgsparky.audio.voice.PaVoiceRouter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ServerRackBlockEntity extends ElectricBlockEntity {
    public static final int SLOTS = 8;
    public static final int OUTPUTS = 4;
    public static final int LINE_INPUTS = 4;
    public static final int TERMINAL_LINE_IN = 2;
    public static final int TERMINAL_OUTPUT = 6;
    public static final int TERMINALS = TERMINAL_OUTPUT + OUTPUTS * 2;

    public static final int NONE = -1;

    public static final int LINE_BASE = 100;

    private static final float MIN_MAINS_VOLTS = 80f;
    private static final float EFFICIENCY = 0.9f;
    private static final float DEFAULT_OUTPUT_OHMS = 0.05f;
    private static final int TRACE_INTERVAL = 10;

    private record RouteKey(GlobalPos rack, int slot) {}

    private SwitchedWire mainsLoad;
    private VoltageSourceCoupling[] outputs;
    private double[] appliedVolts;
    private float[] appliedOhms;

    private final RackModule[] modules = new RackModule[SLOTS];

    private final boolean[] upsBacked = {true, true, true, true, true, true, true, true};
    private final int[] outputRoutes = {NONE, NONE, NONE, NONE};
    private boolean mainsOk;
    private boolean busOn;
    private boolean onBattery;
    private boolean fireInput;
    private int lastStatusHash;

    public ServerRackBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(TERMINALS);
        mainsLoad = builder.connectSwitch(mainsOhms(120f, 5f), builder.terminalNode(0), builder.terminalNode(1), true);
        outputs = new VoltageSourceCoupling[OUTPUTS];
        appliedVolts = new double[OUTPUTS];
        appliedOhms = new float[OUTPUTS];
        for (int i = 0; i < OUTPUTS; i++) {
            outputs[i] = new VoltageSourceCoupling(builder.terminalNode(TERMINAL_OUTPUT + i * 2),
                    builder.terminalNode(TERMINAL_OUTPUT + i * 2 + 1), DEFAULT_OUTPUT_OHMS, 0f);
            appliedOhms[i] = DEFAULT_OUTPUT_OHMS;
            builder.add(outputs[i]);
        }
    }

    private static float mainsOhms(float volts, float watts) {
        return Math.max(1f, volts * volts / watts);
    }

    @Override
    public void tick() {
        super.tick();

        if (level != null && level.isClientSide && FMLEnvironment.dist == Dist.CLIENT)
            ClientSpeakers.trackRack(this);
    }

    @Override
    public void electricalTick() {
        if (mainsLoad == null || outputs == null || !(level instanceof ServerLevel server))
            return;
        long time = server.getGameTime();

        boolean trace = time % TRACE_INTERVAL == 0 || updateSoon;
        updateSoon = false;

        double mainsVolts = Math.abs(mainsLoad.potentialDifference());
        mainsOk = mainsVolts >= MIN_MAINS_VOLTS;
        fireInput = server.hasNeighborSignal(worldPosition) || server.hasNeighborSignal(worldPosition.above());

        double load = 5;
        double backedLoad = 5;
        UpsModule ups = null;
        for (int slot = 0; slot < SLOTS; slot++) {
            RackModule module = modules[slot];
            if (module == null)
                continue;
            double draw = module.type().idleWatts() + (module instanceof AmpModule amp ? amp.totalWatts() / EFFICIENCY : 0);
            load += draw;
            if (module instanceof UpsModule found) {
                if (ups == null)
                    ups = found;
                backedLoad += draw;
            } else if (upsBacked[slot]) {
                backedLoad += draw;
            }
        }
        busOn = mainsOk;
        onBattery = false;
        if (ups != null) {
            ups.update(mainsOk, mainsOk ? load : backedLoad);
            if (!mainsOk && ups.canSupply()) {
                busOn = true;
                onBattery = true;
            }
        }

        for (int slot = 0; slot < SLOTS; slot++) {
            RackModule module = modules[slot];
            if (module == null)
                continue;
            boolean powered = isPowered(slot);
            module.setPowered(powered);
            module.tick(this, server, powered);
        }

        for (RackModule module : modules)
            if (module instanceof AmpModule amp)
                amp.setFeed(amp.isPowered() ? feedFrom(amp.audioIn(), 0) : AudioFeed.EMPTY);
        if (trace)
            refreshPorts();

        driveOutputs();

        if (mainsOk && time % 20 == 0) {
            float charging = ups != null && ups.isCharging() ? UpsModule.CHARGE_WATTS : 0f;
            mainsLoad.setResistance(mainsOhms((float) mainsVolts, (float) load + charging));
        }

        for (int slot = 0; slot < SLOTS; slot++)
            if (modules[slot] instanceof AmpModule amp)
                dispatch(server, slot, amp, trace);

        if (trace) {
            syncStatus();
            setChanged();
        }
    }

    private void driveOutputs() {
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!(modules[slot] instanceof AmpModule amp))
                continue;
            for (int channel = 0; channel < amp.channels(); channel++) {
                double amps = 0;
                int route = route(slot, channel);
                for (int i = 0; i < OUTPUTS; i++)
                    if (outputRoutes[i] == route)
                        amps += Math.abs(outputs[i].getCurrent());
                amp.updateChannel(channel, amps, this);
            }
        }
        for (int i = 0; i < OUTPUTS; i++) {
            int route = outputRoutes[i];
            AmpModule amp = route == NONE ? null : modules[route / 2] instanceof AmpModule found ? found : null;
            double target = amp != null && route % 2 < amp.channels() ? amp.channelVolts(route % 2) : 0;
            float ohms = amp != null ? amp.outputOhms() : DEFAULT_OUTPUT_OHMS;
            if (ohms != appliedOhms[i]) {
                outputs[i].setResistance(ohms);
                appliedOhms[i] = ohms;
            }
            if (target != appliedVolts[i]) {
                outputs[i].setVoltage(target);
                appliedVolts[i] = target;
            }
        }
    }

    private void dispatch(ServerLevel server, int slot, AmpModule amp, boolean trace) {
        RouteKey key = new RouteKey(GlobalPos.of(server.dimension(), worldPosition), slot);
        boolean live = amp.anyLive();
        if (!live || amp.blocksVoice(this))
            PaVoiceRouter.clear(key);

        AudioProgram now = live ? amp.feed().music() : null;
        if (amp.fedProgram != null && !amp.fedProgram.equals(now)) {
            amp.fedSpeakers.forEach(SpeakerBlockEntity::clearProgram);
            amp.fedProgram = null;
            amp.fedSpeakers = Set.of();
        }

        AudioProgram incoming = amp.feed().music();
        boolean changed = incoming != null && !incoming.equals(amp.fedProgram);
        if (!live || !(trace || changed))
            return;

        Set<SpeakerBlockEntity> first = speakersOn(slot, 0, amp);
        Set<SpeakerBlockEntity> second = amp.channels() > 1 ? speakersOn(slot, 1, amp) : Set.of();
        Set<SpeakerBlockEntity> speakers = new HashSet<>(first);
        speakers.addAll(second);
        long holdUntil = server.getGameTime() + AudioLines.PROGRAM_HOLD_TICKS;

        AudioFeed feed = amp.feed();
        if (feed.music() != null) {
            for (SpeakerBlockEntity speaker : speakers) {
                StereoRole role = amp.roleOf(speaker, first, second);
                speaker.receiveProgram(feed.music(), holdUntil, feed.musicGain(), role);
                speaker.setAmpClip(amp.clip(second.contains(speaker) && !first.contains(speaker) ? 1 : 0));
            }
            amp.fedProgram = feed.music();
            amp.fedSpeakers = speakers;
        }
        PaVoiceRouter.publish(key, server, feed.voices(), speakers);
    }

    private Set<SpeakerBlockEntity> speakersOn(int slot, int channel, AmpModule amp) {
        if (amp.channelVolts(channel) <= 0)
            return Set.of();
        Set<SpeakerBlockEntity> found = new HashSet<>();
        int route = route(slot, channel);
        for (int i = 0; i < OUTPUTS; i++)
            if (outputRoutes[i] == route)
                found.addAll(SpeakerLine.trace(level, worldPosition, TERMINAL_OUTPUT + i * 2));
        return found;
    }

    public AudioFeed feedFrom(int source, int depth) {
        if (source == NONE || depth >= AudioSource.MAX_PATCH_DEPTH || level == null)
            return AudioFeed.EMPTY;
        if (source >= LINE_BASE) {
            AudioSource external = SignalPatch.sourceAt(level, worldPosition, TERMINAL_LINE_IN + source - LINE_BASE);
            return external == null ? AudioFeed.EMPTY : external.feed(depth + 1);
        }
        RackModule module = module(source);
        return module == null ? AudioFeed.EMPTY : module.sourceFeed(this, depth);
    }

    public boolean isPatched(int slot) {
        for (RackModule module : modules) {
            if (module instanceof AmpModule amp && amp.audioIn() == slot)
                return true;
            if (module instanceof MixerModule mixer) {
                if (mixer.easInput() == slot)
                    return true;
                for (int channel = 0; channel < MixerModule.CHANNELS; channel++)
                    if (mixer.input(channel) == slot)
                        return true;
            }
        }
        return false;
    }

    private boolean isPlayback(int slot) {
        RackModule module = module(slot);
        return module != null && module.isPlaybackSource();
    }

    private int firstPlayback() {
        for (int s = 0; s < SLOTS; s++)
            if (isPlayback(s))
                return s;
        return NONE;
    }

    public static int route(int slot, int channel) {
        return slot * 2 + channel;
    }

    @Nullable
    public RackModule module(int slot) {
        return slot >= 0 && slot < SLOTS ? modules[slot] : null;
    }

    public int occupantOf(int slot) {
        for (int start = 0; start <= slot && start < SLOTS; start++)
            if (modules[start] != null && start + modules[start].type().units() > slot)
                return start;
        return NONE;
    }

    private boolean fits(int start, int units) {
        if (start < 0 || start + units > SLOTS)
            return false;
        for (int s = start; s < start + units; s++)
            if (occupantOf(s) != NONE)
                return false;
        return true;
    }

    public boolean install(ModuleType type, int slot) {
        int start = Math.min(slot, SLOTS - type.units());
        if (!fits(start, type.units())) {
            start--;
            if (!fits(start, type.units()))
                return false;
        }
        modules[start] = type.create();
        upsBacked[start] = true;
        autoPatch(start);
        notifyUpdate();
        return true;
    }

    public ItemStack remove(int slot) {
        int start = occupantOf(slot);
        if (start == NONE || level == null)
            return ItemStack.EMPTY;
        RackModule module = modules[start];
        module.dropContents(level, worldPosition.above());
        modules[start] = null;
        for (RackModule other : modules) {
            if (other instanceof MixerModule mixer)
                mixer.clearSource(start);
            if (other instanceof AmpModule amp && amp.audioIn() == start)
                amp.setAudioIn(NONE);
        }
        for (int i = 0; i < OUTPUTS; i++)
            if (outputRoutes[i] != NONE && outputRoutes[i] / 2 == start)
                outputRoutes[i] = NONE;
        if (level instanceof ServerLevel server)
            PaVoiceRouter.clear(new RouteKey(GlobalPos.of(server.dimension(), worldPosition), start));
        notifyUpdate();
        return new ItemStack(ModContent.moduleItem(module.type()));
    }

    public void dropAllModules() {
        if (level == null)
            return;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (modules[slot] == null)
                continue;
            ItemStack item = remove(slot);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), item);
        }
    }

    private void autoPatch(int slot) {
        RackModule module = modules[slot];
        if (module instanceof AmpModule amp) {
            int source = firstOf(MixerModule.class);
            amp.setAudioIn(source != NONE ? source : firstPlayback());
            for (int channel = 0; channel < amp.channels(); channel++)
                for (int i = 0; i < OUTPUTS; i++)
                    if (outputRoutes[i] == NONE) {
                        outputRoutes[i] = route(slot, channel);
                        break;
                    }
        } else if (module.isPlaybackSource()) {
            for (RackModule other : modules)
                if (other instanceof MixerModule mixer && patchIntoFreeChannel(mixer, slot))
                    return;
            for (RackModule other : modules)
                if (other instanceof AmpModule amp && amp.audioIn() == NONE)
                    amp.setAudioIn(slot);
        } else if (module instanceof EasModule) {
            for (RackModule other : modules)
                if (other instanceof MixerModule mixer && mixer.easInput() == NONE) {
                    mixer.setEasInput(slot);
                    return;
                }
            for (RackModule other : modules)
                if (other instanceof AmpModule amp && amp.audioIn() == NONE)
                    amp.setAudioIn(slot);
        } else if (module instanceof MixerModule mixer) {
            for (int s = 0; s < SLOTS; s++) {
                if (isPlayback(s))
                    patchIntoFreeChannel(mixer, s);
                if (modules[s] instanceof EasModule && mixer.easInput() == NONE)
                    mixer.setEasInput(s);
            }
            for (RackModule other : modules)
                if (other instanceof AmpModule amp && (amp.audioIn() == NONE || isPlayback(amp.audioIn()) || isEas(amp.audioIn())))
                    amp.setAudioIn(slot);
        }
    }

    private boolean isEas(int source) {
        return source != NONE && source >= 0 && source < SLOTS && modules[source] instanceof EasModule;
    }

    private static boolean patchIntoFreeChannel(MixerModule mixer, int source) {
        for (int channel = 0; channel < MixerModule.CHANNELS; channel++)
            if (mixer.input(channel) == source)
                return true;
        for (int channel = 0; channel < MixerModule.CHANNELS; channel++)
            if (mixer.input(channel) == NONE) {
                mixer.setInput(channel, source);
                return true;
            }
        return false;
    }

    private int firstOf(Class<? extends RackModule> type) {
        for (int s = 0; s < SLOTS; s++)
            if (type.isInstance(modules[s]))
                return s;
        return NONE;
    }

    public int outputRoute(int output) {
        return outputRoutes[output];
    }

    public void setOutputRoute(int output, int route) {
        outputRoutes[output] = route;
        notifyUpdate();
    }

    private List<Integer> sourceOptions(int excludeSlot) {
        List<Integer> options = new ArrayList<>();
        options.add(NONE);
        for (int s = 0; s < SLOTS; s++)
            if (s != excludeSlot && modules[s] != null && modules[s].isAudioSource())
                options.add(s);
        for (int i = 0; i < LINE_INPUTS; i++)
            options.add(LINE_BASE + i);
        return options;
    }

    private List<Integer> mixerChannelOptions(int mixerSlot) {
        return sourceOptions(mixerSlot);
    }

    private List<Integer> easOptions() {
        List<Integer> options = new ArrayList<>();
        options.add(NONE);
        for (int s = 0; s < SLOTS; s++)
            if (modules[s] instanceof EasModule)
                options.add(s);
        return options;
    }

    private List<Integer> routeOptions() {
        List<Integer> options = new ArrayList<>();
        options.add(NONE);
        for (int s = 0; s < SLOTS; s++)
            if (modules[s] instanceof AmpModule amp)
                for (int channel = 0; channel < amp.channels(); channel++)
                    options.add(route(s, channel));
        return options;
    }

    private static int cycle(List<Integer> options, int current, int delta) {
        int index = options.indexOf(current);
        return options.get(Math.floorMod(index + delta, options.size()));
    }

    public void handleAction(Player player, int action, int slot, int arg, int value) {
        int delta = Integer.signum(value) == 0 ? 1 : Integer.signum(value);
        if (action == RackAction.OUTPUT_ROUTE) {
            if (slot >= 0 && slot < OUTPUTS)
                setOutputRoute(slot, cycle(routeOptions(), outputRoutes[slot], delta));
            return;
        }
        RackModule module = module(slot);
        if (module == null)
            return;
        switch (action) {
            case RackAction.EJECT_MODULE -> {
                ItemStack item = remove(slot);
                if (!item.isEmpty() && !player.addItem(item))
                    player.drop(item, false);
            }
            case RackAction.EJECT_DISC -> {
                if (module instanceof PlayerModule playerModule && playerModule.hasDisc()) {
                    ItemStack disc = playerModule.takeDisc();
                    if (!player.addItem(disc))
                        player.drop(disc, false);
                }
            }
            case RackAction.AUDIO_INPUT -> {
                if (module instanceof AmpModule amp)
                    amp.setAudioIn(cycle(sourceOptions(slot), amp.audioIn(), delta));
                else if (module instanceof MixerModule mixer && arg >= 0 && arg < MixerModule.CHANNELS)
                    mixer.setInput(arg, cycle(mixerChannelOptions(slot), mixer.input(arg), delta));
                else if (module instanceof MixerModule mixer && arg == MixerModule.EAS_CHANNEL)
                    mixer.setEasInput(cycle(easOptions(), mixer.easInput(), delta));
            }
            case RackAction.FADER -> {
                if (module instanceof MixerModule mixer && arg >= 0 && arg < MixerModule.CHANNELS)
                    mixer.setFader(arg, mixer.fader(arg) + delta);
                else if (module instanceof MixerModule mixer && arg == MixerModule.EAS_CHANNEL)
                    mixer.setEasLevel(mixer.easLevel() + Integer.signum(delta) * MixerModule.PERCENT_PER_STEP);
            }
            case RackAction.GAIN -> {
                if (module instanceof AmpModule amp && arg >= 0 && arg < amp.channels())
                    amp.adjustGain(arg, delta);
            }
            case RackAction.TOGGLE_MONO -> {
                if (module instanceof PowerAmpModule amp)
                    amp.setMono(!amp.isMono());
            }
            case RackAction.EAS_BUTTON -> {
                if (module instanceof EasModule eas)
                    player.displayClientMessage(eas.pressButton(), true);
            }
            case RackAction.DEAS_BUTTON -> {
                DeasModule.Button button = DeasModule.Button.byId(arg);
                if (module instanceof DeasModule deas && button != null && level != null) {
                    if (button == DeasModule.Button.EJECT) {
                        ItemStack disc = deas.ejectCurrent(level);
                        if (!disc.isEmpty() && !player.addItem(disc))
                            player.drop(disc, false);
                    } else {
                        deas.press(button, level);
                    }
                }
            }
            case RackAction.EAS_WEATHER -> {
                if (module instanceof EasModule eas)
                    player.displayClientMessage(eas.toggleWeather(), true);
            }
            case RackAction.UPS_BACKUP -> {
                if (!(module instanceof UpsModule))
                    upsBacked[slot] = !upsBacked[slot];
            }
            default -> {
                return;
            }
        }
        notifyUpdate();
    }

    private boolean updateSoon;

    @Override
    public void notifyUpdate() {
        super.notifyUpdate();
        updateSoon = true;
        refreshPorts();
    }

    void refreshPorts() {
        if (level == null || level.isClientSide)
            return;
        BlockState state = getBlockState();
        if (!state.hasProperty(ServerRackBlock.OUTPUT_PORTS[0]))
            return;
        BlockState next = state;
        for (int i = 0; i < OUTPUTS; i++) {
            boolean fitted = outputRoutes[i] != NONE || isWired(TERMINAL_OUTPUT + i * 2) || isWired(TERMINAL_OUTPUT + i * 2 + 1);
            next = next.setValue(ServerRackBlock.OUTPUT_PORTS[i], fitted);
        }
        for (int i = 0; i < LINE_INPUTS; i++)
            next = next.setValue(ServerRackBlock.INPUT_PORTS[i], isLineInputUsed(i) || isWired(TERMINAL_LINE_IN + i));

        next = next.setValue(ServerRackBlock.MAINS_POSTS, hasPlainWire(0) || hasPlainWire(1));
        if (next != state)
            level.setBlock(worldPosition, next, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    private boolean isWired(int terminal) {
        if (electricBehaviour == null)
            return false;
        var wires = electricBehaviour.getConnections().get(new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(worldPosition, terminal));
        return wires != null && !wires.isEmpty();
    }

    private boolean hasPlainWire(int terminal) {
        if (electricBehaviour == null)
            return false;
        var wires = electricBehaviour.getConnections().get(new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(worldPosition, terminal));
        if (wires == null)
            return false;
        for (var wire : wires)
            if (!(wire instanceof org.patryk3211.powergrid.electricity.wire.powercord.CordEntity))
                return true;
        return false;
    }

    public boolean isLineInputUsed(int input) {
        int source = LINE_BASE + input;
        for (RackModule module : modules) {
            if (module instanceof AmpModule amp && amp.audioIn() == source)
                return true;
            if (module instanceof MixerModule mixer)
                for (int channel = 0; channel < MixerModule.CHANNELS; channel++)
                    if (mixer.input(channel) == source)
                        return true;
        }
        return false;
    }

    public boolean isBusOn() {
        return busOn;
    }

    public boolean isOnBattery() {
        return onBattery;
    }

    public boolean isPowered(int slot) {
        RackModule module = module(slot);
        if (module == null)
            return false;
        if (module instanceof UpsModule)
            return busOn;
        return mainsOk || (onBattery && upsBacked[slot]);
    }

    public boolean isUpsBacked(int slot) {
        return slot >= 0 && slot < SLOTS && upsBacked[slot];
    }

    public void setUpsBacked(int slot, boolean backed) {
        if (slot >= 0 && slot < SLOTS) {
            upsBacked[slot] = backed;
            notifyUpdate();
        }
    }

    public boolean hasUps() {
        return firstOf(UpsModule.class) != NONE;
    }

    public boolean isMainsOk() {
        return mainsOk;
    }

    public boolean isFireInput() {
        return fireInput;
    }

    public boolean isEmergencyLive() {
        for (RackModule module : modules)
            if (module instanceof AmpModule amp && amp.feed().emergency())
                return true;
        return false;
    }

    private void syncStatus() {
        int hash = Boolean.hashCode(busOn) + 3 * Boolean.hashCode(onBattery) + 7 * Boolean.hashCode(fireInput);
        for (RackModule module : modules)
            hash = 31 * hash + (module == null ? 0 : module.statusHash());
        if (hash != lastStatusHash) {
            lastStatusHash = hash;
            sendData();
        }
    }

    public int configHash() {
        int hash = Arrays.hashCode(outputRoutes) * 31 + Arrays.hashCode(upsBacked);
        if (level == null)
            return hash;
        for (RackModule module : modules) {
            hash *= 31;
            if (module != null) {
                CompoundTag tag = new CompoundTag();
                module.save(tag, level.registryAccess());
                tag.remove("PlayTicks");
                tag.remove("StartedAt");
                tag.remove("Session");
                tag.remove("Charge");
                tag.remove("WeatherTicks");
                tag.remove("Remaining");
                tag.remove("TestTicks");
                tag.remove("StormAnnounced");
                tag.remove("StartTime");
                tag.remove("PausedTicks");
                tag.remove("BootStart");
                tag.remove("SinceAnn");
                tag.remove("LastAnn");
                hash += module.type().hashCode() + tag.hashCode();
            }
        }
        return hash;
    }

    public Component sourceName(int source) {
        if (source == NONE)
            return Component.translatable("gridaudio.rack.none");
        if (source >= LINE_BASE)
            return Component.translatable("gridaudio.rack.line_in", source - LINE_BASE + 1);
        RackModule module = module(source);
        return module == null ? Component.translatable("gridaudio.rack.none")
                : Component.translatable("gridaudio.rack.at_slot", source + 1, shortName(module.type()));
    }

    private static Component shortName(ModuleType type) {
        return Component.translatable("gridaudio.rack.short." + type.id());
    }

    public Component routeName(int route) {
        if (route == NONE || !(module(route / 2) instanceof AmpModule amp))
            return Component.translatable("gridaudio.rack.none");
        if (amp.channels() == 1)
            return Component.translatable("gridaudio.rack.at_slot", route / 2 + 1, shortName(amp.type()));
        return Component.translatable(route % 2 == 0 ? "gridaudio.rack.channel_a" : "gridaudio.rack.channel_b",
                route / 2 + 1, shortName(amp.type()));
    }

    public static Component moduleName(ModuleType type) {
        return Component.translatable("item.pgsparky." + type.id());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        for (int slot = 0; slot < SLOTS; slot++) {
            RackModule module = modules[slot];
            if (module == null)
                continue;
            CompoundTag data = new CompoundTag();
            data.putString("Type", module.type().id());
            module.save(data, registries);
            if (clientPacket)
                module.writeStatus(data);
            tag.put("Module" + slot, data);
        }
        tag.putIntArray("OutputRoutes", outputRoutes.clone());
        byte[] backed = new byte[SLOTS];
        for (int slot = 0; slot < SLOTS; slot++)
            backed[slot] = (byte) (upsBacked[slot] ? 1 : 0);
        tag.putByteArray("UpsBacked", backed);
        if (clientPacket) {
            tag.putBoolean("MainsOk", mainsOk);
            tag.putBoolean("BusOn", busOn);
            tag.putBoolean("OnBattery", onBattery);
            tag.putBoolean("FireInput", fireInput);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        for (int slot = 0; slot < SLOTS; slot++) {
            modules[slot] = null;
            if (!tag.contains("Module" + slot))
                continue;
            CompoundTag data = tag.getCompound("Module" + slot);
            ModuleType type = ModuleType.byId(data.getString("Type"));
            if (type == null)
                continue;
            RackModule module = type.create();
            module.load(data, registries);
            if (clientPacket)
                module.readStatus(data);
            modules[slot] = module;
        }
        int[] routes = tag.getIntArray("OutputRoutes");
        if (routes.length == OUTPUTS)
            System.arraycopy(routes, 0, outputRoutes, 0, OUTPUTS);
        byte[] backed = tag.getByteArray("UpsBacked");
        for (int slot = 0; slot < SLOTS; slot++)
            upsBacked[slot] = backed.length != SLOTS || backed[slot] != 0;
        if (clientPacket) {
            mainsOk = tag.getBoolean("MainsOk");
            busOn = tag.getBoolean("BusOn");
            onBattery = tag.getBoolean("OnBattery");
            fireInput = tag.getBoolean("FireInput");
        }
    }
}
