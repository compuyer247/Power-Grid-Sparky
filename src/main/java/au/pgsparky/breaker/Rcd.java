package au.pgsparky.breaker;

import org.patryk3211.powergrid.electricity.sim.SwitchedWire;

public final class Rcd {
    private Rcd() {}

    public static final double RATED = 0.030;

    private static final double SLACK = 0.0005;
    public static final int TRIP_TICKS = 3;
    public static final float RESISTANCE = 0.004f;

    public static final float TEST_RESISTANCE = 2000f;

    public static final int TEST_TICKS = 8;

    public static double leakage(SwitchedWire active, SwitchedWire neutral) {
        return Math.abs(active.current() - neutral.current());
    }

    public static boolean leaking(SwitchedWire active, SwitchedWire neutral) {
        double load = Math.max(Math.abs(active.current()), Math.abs(neutral.current()));
        return leakage(active, neutral) > RATED + load * SLACK;
    }

    public static boolean settled(SwitchedWire active, SwitchedWire neutral) {
        return active != null && neutral != null && active.getState() && neutral.getState()
                && active.isConverged() && neutral.isConverged();
    }
}
