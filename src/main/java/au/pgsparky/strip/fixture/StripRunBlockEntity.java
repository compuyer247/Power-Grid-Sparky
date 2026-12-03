package au.pgsparky.strip.fixture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import au.pgsparky.block.TubeMount;
import au.pgsparky.strip.fixture.strip.StripPart;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.IMultipartSync;
import org.patryk3211.powergrid.electricity.base.ISynchronizedElement;
import org.patryk3211.powergrid.electricity.base.ProxyElectricBehaviour;
import org.patryk3211.powergrid.electricity.light.factorylight.SharedFilamentWire;
import org.patryk3211.powergrid.electricity.light.factorylight.TopLevelSharedFilamentWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

import java.util.function.Consumer;

// Run wiring adapted from Power Grid's FactoryLightBlockEntity (Apache-2.0, patryk3211).
public abstract class StripRunBlockEntity extends StripFixtureBlockEntity implements IMultipartSync {
    public static final int MAX_RUN = 256;

    private final SharedFilamentWire filament = new SharedFilamentWire();

    private TopLevelSharedFilamentWire masterFilament;

    protected StripRunBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    protected Direction.Axis axis() {
        return TubeMount.runAxis(getBlockState());
    }

    protected StripPart part() {
        return getBlockState().getValue(StripPart.PROPERTY);
    }

    private boolean sameRun(BlockState state) {
        return TubeMount.sameRun(getBlockState(), state);
    }

    @Nullable
    private BlockPos getController() {
        if(level == null)
            return null;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, -1);
            if(!level.isLoaded(pos))
                return null;
            var state = level.getBlockState(pos);
            if(!sameRun(state))
                return null;
            if(state.getValue(StripPart.PROPERTY).isController())
                return pos;
        }
        return null;
    }

    @Nullable
    private StripRunBlockEntity controllerEntity() {
        var pos = getController();
        if(pos == null || level == null)
            return null;
        return level.getBlockEntity(pos) instanceof StripRunBlockEntity be ? be : null;
    }

    @Override
    public ElectricBehaviour specifyElectricBehaviour() {
        if(!part().isController())
            return new ProxyElectricBehaviour(this, this::getController);
        return super.specifyElectricBehaviour();
    }

    private void spreadFilament() {
        if(level == null)
            return;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, 1);
            if(!level.isLoaded(pos))
                break;
            var state = level.getBlockState(pos);
            if(!sameRun(state))
                break;
            if(level.getBlockEntity(pos) instanceof StripRunBlockEntity be)
                be.filament.setSimWire(masterFilament);
            if(!state.getValue(StripPart.PROPERTY).hasPositiveNeighbour())
                break;
        }
    }

    private void grabFilament() {
        var controller = controllerEntity();
        if(controller != null)
            filament.setSimWire(controller.masterFilament);
    }

    @Override
    public void tick() {
        if(level != null && !level.isClientSide && filament.getSimWire() == null) {
            if(part().isController()) {
                filament.setSimWire(masterFilament);
                spreadFilament();
            } else {
                grabFilament();
            }
        }

        super.tick();

        boolean shouldBeController = part().isController();
        boolean isController = !(electricBehaviour instanceof ProxyElectricBehaviour);
        if(shouldBeController != isController) {
            var wires = electricBehaviour.wires();
            var old = electricBehaviour;
            if(shouldBeController) {
                electricBehaviour = new ElectricBehaviour(this);
            } else {
                old.pause();
                electricBehaviour = new ProxyElectricBehaviour(this, this::getController);
            }
            electricBehaviour.setSyncAppender(bulbState);
            electricBehaviour.inheritConnections(old);
            removeBehaviour(ElectricBehaviour.TYPE);
            attachBehaviourLate(electricBehaviour);

            wires.forEach(TransmissionLinePart::refreshEndpointNodes);
            old.remove();
            if(shouldBeController) {
                filament.setSimWire(masterFilament);
                spreadFilament();
            } else {
                filament.setSimWire(null);
                grabFilament();
            }
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(level == null || level.isClientSide)
            return;

        if(part().isController()) {
            if(filament.getSimWire() != masterFilament) {
                filament.setSimWire(masterFilament);
                spreadFilament();
            }
        } else {
            var controller = controllerEntity();
            if(controller != null && filament.getSimWire() != controller.masterFilament)
                filament.setSimWire(controller.masterFilament);
        }
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        masterFilament = new TopLevelSharedFilamentWire(builder.terminalNode(0), builder.terminalNode(1));
        builder.add(masterFilament);
    }

    @Override
    public SwitchedWire getFilament() {
        return filament;
    }

    @Override
    public void forSync(Consumer<ISynchronizedElement> consumer) {
        consumer.accept(electricBehaviour);
        if(level == null)
            return;
        var axis = axis();
        var pos = worldPosition;
        for(int i = 0; i < MAX_RUN; ++i) {
            pos = pos.relative(axis, 1);
            if(!level.isLoaded(pos))
                break;
            var state = level.getBlockState(pos);
            if(!sameRun(state))
                break;
            if(level.getBlockEntity(pos) instanceof StripRunBlockEntity be)
                consumer.accept(be.electricBehaviour);
            if(!state.getValue(StripPart.PROPERTY).hasPositiveNeighbour())
                break;
        }
    }

    @Override
    public void remove() {
        filament.setSimWire(null);
        super.remove();
    }
}
