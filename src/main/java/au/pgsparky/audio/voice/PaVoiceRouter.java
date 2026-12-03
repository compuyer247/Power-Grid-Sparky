package au.pgsparky.audio.voice;

import au.pgsparky.audio.content.SpeakerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class PaVoiceRouter {
    private static final int MAX_SPEAKERS_PER_LISTENER = 6;

    private static final long ROUTE_LIFETIME_NANOS = TimeUnit.MILLISECONDS.toNanos(1500);

    public record Target(BlockPos pos, Vec3 at, float level, double range, Set<UUID> listeners) {}

    public record Route(ServerLevel level, Map<UUID, Float> voices, List<Target> targets, long expiresAt) {
        boolean isLive(long now) {
            return now - expiresAt < 0;
        }
    }

    private static final Map<Object, Route> ROUTES = new ConcurrentHashMap<>();

    public static void publish(Object amp, ServerLevel level, Map<UUID, Float> voices,
                               Collection<SpeakerBlockEntity> speakers) {
        if (voices.isEmpty() || speakers.isEmpty()) {
            ROUTES.remove(amp);
            return;
        }

        List<SpeakerBlockEntity> live = speakers.stream()
                .filter(s -> !s.isSubwoofer() && s.lineLevel() > 0f).toList();
        Map<SpeakerBlockEntity, Set<UUID>> listeners = new HashMap<>();
        for (ServerPlayer player : level.players()) {
            Vec3 ear = player.getEyePosition();
            live.stream()
                    .filter(s -> s.getBlockPos().getCenter().distanceToSqr(ear) <= s.listenRange() * s.listenRange())
                    .sorted(Comparator.comparingDouble(s -> s.getBlockPos().getCenter().distanceToSqr(ear)))
                    .limit(MAX_SPEAKERS_PER_LISTENER)
                    .forEach(s -> listeners.computeIfAbsent(s, k -> new HashSet<>()).add(player.getUUID()));
        }

        List<Target> targets = new ArrayList<>();
        listeners.forEach((speaker, ids) -> targets.add(new Target(speaker.getBlockPos(),
                speaker.soundPosition(), speaker.lineLevel(), speaker.listenRange(), Set.copyOf(ids))));
        if (targets.isEmpty()) {
            ROUTES.remove(amp);
            return;
        }
        ROUTES.put(amp, new Route(level, Map.copyOf(voices), List.copyOf(targets), System.nanoTime() + ROUTE_LIFETIME_NANOS));
    }

    public static void clear(Object amp) {
        ROUTES.remove(amp);
    }

    public static void clearAll() {
        ROUTES.clear();
    }

    public static List<Route> routesFor(UUID talker) {
        long now = System.nanoTime();
        List<Route> result = new ArrayList<>(1);
        for (Route route : ROUTES.values())
            if (route.isLive(now) && route.voices().containsKey(talker))
                result.add(route);
        return result;
    }

    private PaVoiceRouter() {}
}
