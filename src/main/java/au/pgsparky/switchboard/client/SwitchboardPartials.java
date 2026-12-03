package au.pgsparky.switchboard.client;

import au.pgsparky.PGSparky;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class SwitchboardPartials {
    private SwitchboardPartials() {}

    public static final PartialModel LIGHTS_KNOB = block("lights_knob");
    public static final PartialModel EMERGENCY_KNOB = block("emergency_knob");

    private static PartialModel block(String name) {
        return PartialModel.of(PGSparky.asResource("block/lighting_switchboard/" + name));
    }

    public static void init() {
    }
}
