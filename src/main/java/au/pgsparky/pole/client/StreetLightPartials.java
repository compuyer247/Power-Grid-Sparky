package au.pgsparky.pole.client;

import au.pgsparky.PGSparky;
import au.pgsparky.pole.StreetLightKind;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class StreetLightPartials {
    private StreetLightPartials() {}

    public static final PartialModel LED_LIT = block("led_street_light", "lit");
    public static final PartialModel LED_GLOW = block("led_street_light", "glow");
    public static final PartialModel SODIUM_LIT = block("sodium_street_light", "lit");
    public static final PartialModel SODIUM_GLOW = block("sodium_street_light", "glow");

    public static PartialModel lit(StreetLightKind kind) {
        return kind == StreetLightKind.SODIUM ? SODIUM_LIT : LED_LIT;
    }

    public static PartialModel glow(StreetLightKind kind) {
        return kind == StreetLightKind.SODIUM ? SODIUM_GLOW : LED_GLOW;
    }

    private static PartialModel block(String folder, String name) {
        return PartialModel.of(PGSparky.asResource("block/" + folder + "/" + name));
    }

    public static void init() {
    }
}
