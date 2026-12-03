package au.pgsparky.led.client;

import au.pgsparky.PGSparky;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class LedPartials {
    private LedPartials() {}

    public record PanelPartials(PartialModel litCore, PartialModel litNeg, PartialModel litPos,
                      PartialModel glowCore, PartialModel glowNeg, PartialModel glowPos) {
        static PanelPartials of(String folder) {
            return new PanelPartials(block(folder, "lit_core"), block(folder, "lit_neg"), block(folder, "lit_pos"),
                    block(folder, "glow_core"), block(folder, "glow_neg"), block(folder, "glow_pos"));
        }
    }

    public static final PanelPartials SURFACE = PanelPartials.of("led_panel");
    public static final PanelPartials CEILING = PanelPartials.of("led_ceiling_panel");

    public record FixturePartials(PartialModel lit, PartialModel glow) {}

    public static final FixturePartials DOWNLIGHT = new FixturePartials(block("led_downlight", "lit"), block("led_downlight", "glow"));
    public static final FixturePartials TILE_DOWNLIGHT = new FixturePartials(block("ceiling_tile_led_downlight", "lit"),
            block("ceiling_tile_led_downlight", "glow"));
    public static final FixturePartials HIGH_BAY = new FixturePartials(block("led_high_bay", "lit"), block("led_high_bay", "glow"));

    private static PartialModel block(String folder, String name) {
        return PartialModel.of(PGSparky.asResource("block/" + folder + "/" + name));
    }

    public static void init() {
    }
}
