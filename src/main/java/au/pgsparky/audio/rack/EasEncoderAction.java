package au.pgsparky.audio.rack;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.eas.WarningNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record EasEncoderAction(BlockPos pos, int slot, int op, int area, int value, int x, int z, String name) implements CustomPacketPayload {
    private static final double MAX_DISTANCE_SQR = 8 * 8;

    private static final int MAX_NAME_BYTES = 64;

    public static final Type<EasEncoderAction> TYPE = new Type<>(GridAudio.id("eas_encoder_action"));
    public static final StreamCodec<FriendlyByteBuf, EasEncoderAction> CODEC = StreamCodec.of(
            (buf, a) -> {
                buf.writeBlockPos(a.pos);
                buf.writeVarInt(a.slot);
                buf.writeVarInt(a.op);
                buf.writeVarInt(a.area);
                buf.writeVarInt(a.value);
                buf.writeVarInt(a.x);
                buf.writeVarInt(a.z);
                buf.writeUtf(a.name, MAX_NAME_BYTES);
            },
            buf -> new EasEncoderAction(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readUtf(MAX_NAME_BYTES)));

    @Override
    public Type<EasEncoderAction> type() {
        return TYPE;
    }

    private static void handle(EasEncoderAction payload, IPayloadContext context) {
        Player player = context.player();
        if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE_SQR)
            return;
        if (!(player.level() instanceof ServerLevel level) || !level.isLoaded(payload.pos()))
            return;
        if (Math.abs(payload.x()) > 30_000_000 || Math.abs(payload.z()) > 30_000_000
                || payload.value() < 0 || payload.value() > WarningNetwork.MAX_RADIUS * 2)
            return;
        if (level.getBlockEntity(payload.pos()) instanceof ServerRackBlockEntity rack
                && rack.module(payload.slot()) instanceof EasEncoderModule encoder) {
            player.displayClientMessage(encoder.handle(level, payload.op(), payload.area(), payload.value(),
                    payload.x(), payload.z(), payload.name()), true);
            rack.notifyUpdate();
        }
    }

    @EventBusSubscriber(modid = GridAudio.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, CODEC, EasEncoderAction::handle);
        }

        private Registration() {}
    }
}
