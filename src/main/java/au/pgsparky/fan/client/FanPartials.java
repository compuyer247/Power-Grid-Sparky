package au.pgsparky.fan.client;

import au.pgsparky.PGSparky;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class FanPartials {
    private FanPartials() {}

    public static final PartialModel HUB = block("hub");

    public static final PartialModel BLADE = block("blade");

    public static final PartialModel MOTOR = block("motor");

    public static final PartialModel STEM = block("stem");

    private static PartialModel block(String name) {
        return PartialModel.of(PGSparky.asResource("block/exhaust_fan/" + name));
    }

    public static void init() {
    }
}
