package au.pgsparky.audio.rack;

import au.pgsparky.audio.GridAudio;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RackAction(BlockPos pos, int action, int slot, int arg, int value) implements CustomPacketPayload {
    public static final int EJECT_MODULE = 0;
    public static final int EJECT_DISC = 1;
    public static final int AUDIO_INPUT = 2;
    public static final int FADER = 3;
    public static final int GAIN = 4;
    public static final int TOGGLE_MONO = 5;
    public static final int EAS_BUTTON = 6;
    public static final int EAS_WEATHER = 7;
    public static final int OUTPUT_ROUTE = 8;
    public static final int DEAS_BUTTON = 9;

    public static final int UPS_BACKUP = 10;

    private static final double MAX_DISTANCE_SQR = 8 * 8;

    public static final Type<RackAction> TYPE = new Type<>(GridAudio.id("rack_action"));
    public static final StreamCodec<FriendlyByteBuf, RackAction> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RackAction::pos,
            ByteBufCodecs.VAR_INT, RackAction::action,
            ByteBufCodecs.VAR_INT, RackAction::slot,
            ByteBufCodecs.VAR_INT, RackAction::arg,
            ByteBufCodecs.VAR_INT, RackAction::value,
            RackAction::new);

    @Override
    public Type<RackAction> type() {
        return TYPE;
    }

    private static void handle(RackAction payload, IPayloadContext context) {
        Player player = context.player();
        if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE_SQR)
            return;
        if (!player.level().isLoaded(payload.pos()))
            return;
        if (player.level().getBlockEntity(payload.pos()) instanceof ServerRackBlockEntity rack)
            rack.handleAction(player, payload.action(), payload.slot(), payload.arg(), payload.value());
    }

    @EventBusSubscriber(modid = GridAudio.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, CODEC, RackAction::handle);
        }

        private Registration() {}
    }
}
