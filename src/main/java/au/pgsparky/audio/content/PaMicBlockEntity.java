package au.pgsparky.audio.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

import java.util.Map;
import java.util.UUID;

public class PaMicBlockEntity extends ElectricBlockEntity implements AudioSource {
    public static final int OUTPUT = 2;
    private static final float MIN_VOLTS = 80f;

    private static final float LOAD_OHMS = 2000f;
    private static final double MAX_DISTANCE_SQR = 6 * 6;

    private ElectricWire load;
    private boolean powered;
    @Nullable private UUID talker;

    public PaMicBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(3);
        load = builder.connect(LOAD_OHMS, builder.terminalNode(0), builder.terminalNode(1));
    }

    @Override
    public void electricalTick() {
        if (load == null || !(level instanceof ServerLevel server))
            return;
        powered = Math.abs(load.potentialDifference()) >= MIN_VOLTS;
        if (talker != null && server.getGameTime() % 5 == 0) {
            Player player = server.getPlayerByUUID(talker);
            boolean inReach = player != null && player.isAlive()
                    && player.distanceToSqr(worldPosition.getCenter()) <= MAX_DISTANCE_SQR;
            if (!inReach) {
                talker = null;
                if (player != null)
                    player.displayClientMessage(Component.translatable("gridaudio.mic.off"), true);
            }
        }
    }

    public Component toggle(ServerPlayer player) {
        if (player.getUUID().equals(talker)) {
            talker = null;
            return Component.translatable("gridaudio.mic.off");
        }
        if (talker != null)
            return Component.translatable("gridaudio.mic.busy");
        if (!powered)
            return Component.translatable("gridaudio.mic.no_power");
        talker = player.getUUID();
        return Component.translatable("gridaudio.mic.on");
    }

    @Override
    public int outputTerminal() {
        return OUTPUT;
    }

    @Override
    public AudioFeed feed(int depth) {
        if (!powered || talker == null)
            return AudioFeed.EMPTY;
        return new AudioFeed(null, 0f, Map.of(talker, 1f));
    }
}
