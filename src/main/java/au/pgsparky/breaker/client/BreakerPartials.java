package au.pgsparky.breaker.client;

import au.pgsparky.PGSparky;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class BreakerPartials {
    private BreakerPartials() {}

    public static final PartialModel BREAKER = block("breaker");

    public static final PartialModel TOGGLE = block("toggle");

    public static final PartialModel FLAG_ON = block("flag_on");
    public static final PartialModel FLAG_OFF = block("flag_off");
    public static final PartialModel TRIP_FLAG = block("trip_flag");

    public static final PartialModel RCD = block("rcd");
    public static final PartialModel RCD_TOGGLE = block("rcd_toggle");
    public static final PartialModel RCD_BUTTON = block("rcd_button");

    public static final PartialModel MAIN_1 = block("main_1");
    public static final PartialModel MAIN_TOGGLE_1 = block("main_toggle_1");

    public static final PartialModel MAIN_2 = block("main_2");
    public static final PartialModel MAIN_TOGGLE_2 = block("main_toggle_2");

    private static PartialModel block(String name) {
        return PartialModel.of(PGSparky.asResource("block/breaker_box/" + name));
    }

    public static void init() {
    }
}
