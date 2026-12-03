package au.pgsparky.block;

import au.pgsparky.client.FluorescentClientEffects;
import au.pgsparky.sound.HumTracker;
import au.pgsparky.tube.FluorescentTubeState;
import au.pgsparky.tube.ITubeFixture;
import au.pgsparky.tube.TubeSockets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IMultipartSync;
import org.patryk3211.powergrid.electricity.base.ISynchronizedElement;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.electricity.light.factorylight.SharedFilamentWire;
import org.patryk3211.powergrid.electricity.light.factorylight.TopLevelSharedFilamentWire;
import org.patryk3211.powergrid.electricity.light.fixture.AbstractLightFixtureBlockEntity;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

import java.util.function.Consumer;

import static au.pgsparky.block.FluorescentFixtureBlock.LAMP_A;
import static au.pgsparky.block.FluorescentFixtureBlock.LAMP_B;
import static au.pgsparky.block.FluorescentFixtureBlock.LINK_NEG;
import static au.pgsparky.block.FluorescentFixtureBlock.LINK_POS;

// Run wiring adapted from Power Grid's FactoryLightBlockEntity (Apache-2.0, patryk3211).
public class FluorescentFixtureBlockEntity extends AbstractLightFixtureBlockEntity implements IMultipartSync, ITubeFixture {
    public static final int TUBES = 2;

    private static final int MAX_RUN = 256;
    private static final int STATE_UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_IMMEDIATE;

    private final SharedFilamentWire filament = new SharedFilamentWire();

    private TopLevelSharedFilamentWire masterFilament;

    public final FixtureVisuals visuals;

    private final LightProjector projector = new LightProjector();

    public FluorescentFixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, false);
        this.visuals = new FixtureVisuals(pos.asLong(), TUBES);
        setLazyTickRate(10);
    }

    private boolean isController() {
        return !getBlockState().getValue(LINK_NEG);
    }

    @Nullable
    private BlockPos findController() {
        if (level == null)
            return null;
        BlockState self = getBlockState();
        Direction.Axis axis = TubeMount.runAxis(self);
        BlockPos pos = worldPosition;
        BlockState state = self;
        for (int i = 0; i < MAX_RUN && state.getValue(LINK_NEG); i++) {
            pos = pos.relative(axis, -1);
            if (!level.isLoaded(pos))
                return null;
            state = level.getBlockState(pos);
            if (!TubeMount.sameRun(self, state))
                return null;
        }
        return state.getValue(LINK_NEG) ? null : pos;
    }

    @Nullable
    private FluorescentFixtureBlockEntity findControllerEntity() {
        BlockPos pos = findController();
        if (pos == null || level == null)
            return null;
        return level.getBlockEntity(pos) instanceof FluorescentFixtureBlockEntity be ? be : null;
    }

    private void forEachDownstream(Consumer<FluorescentFixtureBlockEntity> action) {
        if (level == null)
            return;
        BlockState self = getBlockState();
        Direction.Axis axis = TubeMount.runAxis(self);
        BlockPos pos = worldPosition;
        BlockState state = self;
        for (int i = 0; i < MAX_RUN && state.getValue(LINK_POS); i++) {
            pos = pos.relative(axis, 1);
            if (!level.isLoaded(pos))
                return;
            state = level.getBlockState(pos);
            if (!TubeMount.sameRun(self, state))
                return;
            if (level.getBlockEntity(pos) instanceof FluorescentFixtureBlockEntity be)
                action.accept(be);
        }
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        if (getBlockState().getValue(LINK_NEG))
            return new ProxyElectricBehaviour(this, this::findController);
        return super.specifyElectricBehaviour();
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        masterFilament = new TopLevelSharedFilamentWire(builder.terminalNode(0), builder.terminalNode(1));
        builder.add(masterFilament);
    }

    private void spreadFilament() {
        if (masterFilament == null)
            return;
        forEachDownstream(be -> be.filament.setSimWire(masterFilament));
    }

    private void grabFilament() {
        FluorescentFixtureBlockEntity controller = findControllerEntity();
        if (controller != null && controller != this && controller.masterFilament != null)
            filament.setSimWire(controller.masterFilament);
    }

    private void syncFilament() {
        if (isController()) {
            if (masterFilament != null && filament.getSimWire() != masterFilament) {
                filament.setSimWire(masterFilament);
                spreadFilament();
            }
        } else if (filament.getSimWire() == null) {
            grabFilament();
        }
    }

    private void ensureBehaviourRole() {
        boolean shouldBeController = isController();
        boolean controller = !(electricBehaviour instanceof ProxyElectricBehaviour);
        if (shouldBeController == controller)
            return;

        var wires = electricBehaviour.wires();
        var old = electricBehaviour;
        if (shouldBeController) {
            electricBehaviour = new ElectricBehaviour(this);
        } else {
            old.pause();
            electricBehaviour = new ProxyElectricBehaviour(this, this::findController);
        }
        electricBehaviour.setSyncAppender(bulbState);
        electricBehaviour.inheritConnections(old);
        removeBehaviour(ElectricBehaviour.TYPE);
        attachBehaviourLate(electricBehaviour);

        wires.forEach(TransmissionLinePart::refreshEndpointNodes);
        old.remove();

        if (shouldBeController) {
            filament.setSimWire(masterFilament);
            spreadFilament();
        } else {
            masterFilament = null;
            filament.setSimWire(null);
            grabFilament();
        }
    }

    @Override
    public void tick() {
        syncFilament();
        super.tick();
        ensureBehaviourRole();
        if (level == null)
            return;
        if (level.isClientSide) {
            FluorescentClientEffects.tick(this);
            HumTracker.update(this, isHumming());
        } else {
            projector.tick(this, projectsLight() ? getPowerLevel() : 0);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();

        if (level != null && !isController())
            grabFilament();
        if (level != null && !level.isClientSide)
            projector.lazyTick(this);
    }

    private boolean projectsLight() {
        return getBlockState().getBlock() instanceof IProjectsLight && !TubeMount.of(getBlockState()).onWall();
    }

    @Override
    public void forSync(Consumer<ISynchronizedElement> consumer) {
        consumer.accept(electricBehaviour);
        forEachDownstream(be -> consumer.accept(be.getElectricBehaviour()));
    }

    @Override
    public SwitchedWire getFilament() {
        return filament;
    }

    @Override
    public int tubeCapacity() {
        return TUBES;
    }

    @Override
    public int getPowerLevel() {
        BlockState state = getBlockState();
        return Math.max(state.getValue(LAMP_A).powerLevel(), state.getValue(LAMP_B).powerLevel());
    }

    @Override
    public void setPowerLevel(int bulbPower) {
        applyLampStates(lampStateFor(0, bulbPower), lampStateFor(1, bulbPower));
    }

    @Override
    public void refreshLampState() {
        int power = getPowerLevel();
        applyLampStates(lampStateFor(0, power), lampStateFor(1, power));
    }

    @Override
    public void tubesChanged() {
        lightBulbChanged();
    }

    @Nullable
    public DyeColor tubeColor(int tube) {
        return bulbState instanceof FluorescentTubeState tubes ? tubes.color(tube) : null;
    }

    private LampState lampStateFor(int tube, int bulbPower) {
        if (bulbState == null)
            return LampState.EMPTY;
        if (bulbState instanceof FluorescentTubeState tubes)
            return tubes.lampState(tube);
        if (bulbState.isBurned())
            return LampState.DEAD;
        return bulbPower >= 2 ? LampState.ON : bulbPower == 1 ? LampState.DIM : LampState.OFF;
    }

    private void applyLampStates(LampState a, LampState b) {
        if (level == null || level.isClientSide)
            return;
        BlockState state = getBlockState();
        if (!state.hasProperty(LAMP_A) || (state.getValue(LAMP_A) == a && state.getValue(LAMP_B) == b))
            return;
        level.setBlock(worldPosition, state.setValue(LAMP_A, a).setValue(LAMP_B, b), STATE_UPDATE_FLAGS);
    }

    @Override
    protected void lightBulbChanged() {
        super.lightBulbChanged();
        refreshLampState();
    }

    @Override
    public boolean isHumming() {
        BlockState state = getBlockState();
        return state.hasProperty(LAMP_A) && (state.getValue(LAMP_A).isLit() || state.getValue(LAMP_B).isLit());
    }

    @Override
    public float humPitch() {
        return bulbState instanceof FluorescentTubeState tubes ? tubes.humPitch() : 1f;
    }

    public boolean replaceTube(Player player, InteractionHand hand, ItemStack stack) {
        return TubeSockets.use(this, player, hand, stack);
    }

    public void ejectTube(@Nullable Player player) {
        if (bulbState == null || level == null || level.isClientSide)
            return;
        TubeSockets.giveBack(this, player);
        bulbState = null;
        lightBulbChanged();
    }

    @Override
    public void destroy() {
        super.destroy();

        if (level != null && !level.isClientSide && bulbState != null) {
            TubeSockets.giveBack(this, null);
            bulbState = null;
        }
    }

    @Override
    public void remove() {
        filament.setSimWire(null);
        if (level != null && !level.isClientSide)
            projector.remove(this);
        if (level != null && level.isClientSide)
            HumTracker.update(this, false);
        super.remove();
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1);
    }

    public boolean isTroffer() {
        return getBlockState().getBlock() instanceof FluorescentTrofferBlock;
    }
}
