package au.pgsparky.audio.library;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.audio.client.LibraryClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = GridAudio.MOD_ID)
public final class LibraryNetwork {
    public static final int CHUNK_BYTES = 64 * 1024;
    private static final int CHUNKS_PER_TICK = 4;
    private static final int MAX_QUEUED = 32;

    public record TrackRequest(String hash) implements CustomPacketPayload {
        public static final Type<TrackRequest> TYPE = new Type<>(GridAudio.id("track_request"));
        public static final StreamCodec<FriendlyByteBuf, TrackRequest> CODEC = CustomPacketPayload.codec(
                (payload, buffer) -> buffer.writeUtf(payload.hash, 64), buffer -> new TrackRequest(buffer.readUtf(64)));

        @Override
        public Type<TrackRequest> type() {
            return TYPE;
        }
    }

    public record TrackChunk(String hash, String extension, long total, long offset, byte[] data) implements CustomPacketPayload {
        public static final Type<TrackChunk> TYPE = new Type<>(GridAudio.id("track_chunk"));
        public static final StreamCodec<FriendlyByteBuf, TrackChunk> CODEC = CustomPacketPayload.codec(
                (payload, buffer) -> {
                    buffer.writeUtf(payload.hash, 64);
                    buffer.writeUtf(payload.extension, 4);
                    buffer.writeLong(payload.total);
                    buffer.writeLong(payload.offset);
                    buffer.writeByteArray(payload.data);
                },
                buffer -> new TrackChunk(buffer.readUtf(64), buffer.readUtf(4), buffer.readLong(), buffer.readLong(),
                        buffer.readByteArray(CHUNK_BYTES)));

        @Override
        public Type<TrackChunk> type() {
            return TYPE;
        }
    }

    private static final class Transfer {
        final String hash;
        final String extension;
        final RandomAccessFile file;
        final long total;
        long sent;

        Transfer(String hash, String extension, Path path) throws IOException {
            this.hash = hash;
            this.extension = extension;
            this.file = new RandomAccessFile(path.toFile(), "r");
            this.total = file.length();
        }

        void close() {
            try {
                file.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static final Map<UUID, ArrayDeque<Transfer>> QUEUES = new ConcurrentHashMap<>();

    private static void handleRequest(TrackRequest request, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !LibraryTrack.isValidHash(request.hash()))
            return;
        Path path = MusicLibrary.current().files().get(request.hash());
        if (path == null) {
            refuse(player, request.hash());
            return;
        }
        ArrayDeque<Transfer> queue = QUEUES.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
        if (queue.size() >= MAX_QUEUED || queue.stream().anyMatch(t -> t.hash.equals(request.hash())))
            return;
        String name = path.getFileName().toString();
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT);
        try {
            queue.add(new Transfer(request.hash(), extension, path));
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not open {} for sending", name, e);
            refuse(player, request.hash());
        }
    }

    private static void refuse(ServerPlayer player, String hash) {
        PacketDistributor.sendToPlayer(player, new TrackChunk(hash, "ogg", -1, 0, new byte[0]));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        Iterator<Map.Entry<UUID, ArrayDeque<Transfer>>> entries = QUEUES.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<UUID, ArrayDeque<Transfer>> entry = entries.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            ArrayDeque<Transfer> queue = entry.getValue();
            if (player == null) {
                queue.forEach(Transfer::close);
                entries.remove();
                continue;
            }
            for (int i = 0; i < CHUNKS_PER_TICK && !queue.isEmpty(); i++)
                sendChunk(player, queue);
            if (queue.isEmpty())
                entries.remove();
        }
    }

    private static void sendChunk(ServerPlayer player, ArrayDeque<Transfer> queue) {
        Transfer transfer = queue.peek();
        try {
            byte[] data = new byte[(int) Math.min(CHUNK_BYTES, transfer.total - transfer.sent)];
            transfer.file.seek(transfer.sent);
            transfer.file.readFully(data);
            PacketDistributor.sendToPlayer(player, new TrackChunk(transfer.hash, transfer.extension, transfer.total, transfer.sent, data));
            transfer.sent += data.length;
            if (transfer.sent >= transfer.total) {
                transfer.close();
                queue.poll();
            }
        } catch (IOException e) {
            GridAudio.LOGGER.warn("Could not send a music track", e);
            refuse(player, transfer.hash);
            transfer.close();
            queue.poll();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ArrayDeque<Transfer> queue = QUEUES.remove(event.getEntity().getUUID());
        if (queue != null)
            queue.forEach(Transfer::close);
    }

    @EventBusSubscriber(modid = GridAudio.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            var registrar = event.registrar("1");
            registrar.playToServer(TrackRequest.TYPE, TrackRequest.CODEC, LibraryNetwork::handleRequest);
            registrar.playToClient(TrackChunk.TYPE, TrackChunk.CODEC, (payload, context) -> LibraryClient.onChunk(payload));
        }

        private Registration() {}
    }

    private LibraryNetwork() {}
}
