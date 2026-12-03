package au.pgsparky.breaker;

import au.pgsparky.PGSparky;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = PGSparky.MOD_ID)
public final class ShortCircuits {
    private ShortCircuits() {}

    public static final int HOLD_TICKS = 3;

    private record Candidate(float voltsLeft, int rating, Runnable trip) {
        boolean nearerThan(Candidate other) {
            return Math.abs(voltsLeft - other.voltsLeft) < 1e-4f ? rating < other.rating : voltsLeft < other.voltsLeft;
        }
    }

    private static final Map<Level, Map<ElectricalNetwork, Candidate>> SHORTS = new WeakHashMap<>();
    private static final Map<ElectricalNetwork, Long> HOLD_UNTIL = new WeakHashMap<>();

    public static void seen(Level level, ElectricalNetwork network, float voltsLeft, int rating, Runnable trip) {
        Long hold = HOLD_UNTIL.get(network);
        if (hold != null && level.getGameTime() < hold)
            return;
        SHORTS.computeIfAbsent(level, l -> new IdentityHashMap<>())
                .merge(network, new Candidate(Float.isFinite(voltsLeft) ? voltsLeft : 1f, rating, trip),
                        (was, now) -> now.nearerThan(was) ? now : was);
    }

    @SubscribeEvent
    public static void afterTick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        Map<ElectricalNetwork, Candidate> shorts = level.isClientSide ? null : SHORTS.remove(level);
        if (shorts == null)
            return;
        shorts.forEach((network, nearest) -> {
            HOLD_UNTIL.put(network, level.getGameTime() + HOLD_TICKS);
            nearest.trip.run();
        });
    }
}
