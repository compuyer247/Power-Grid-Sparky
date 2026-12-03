package au.pgsparky.strip.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import au.pgsparky.PGSparky;

public final class StripPartials {
    private StripPartials() {}

    public static final PartialModel TUBE_OFF = block("fluorescent_strip/tube/tube_off");
    public static final PartialModel TUBE_ON = block("fluorescent_strip/tube/tube_on");
    public static final PartialModel TUBE_PREHEAT = block("fluorescent_strip/tube/tube_preheat");
    public static final PartialModel TUBE_BURNT = block("fluorescent_strip/tube/tube_dead");

    public static final PartialModel TUBE_CAPS = block("fluorescent_strip/tube/tube_caps");

    public static final PartialModel TUBE_ENDS = block("fluorescent_strip/tube/tube_ends_glow");

    public static final PartialModel TUBE_HALO = block("fluorescent_strip/tube/tube_halo");

    public static final PartialModel TROFFER_GLOW = block("fluorescent_strip_troffer/troffer_glow");

    public static final PartialModel CFL_OFF = block("fluorescent_strip/tube/cfl_off");
    public static final PartialModel CFL_ON = block("fluorescent_strip/tube/cfl_on");
    public static final PartialModel CFL_BROKEN = block("fluorescent_strip/tube/cfl_broken");
    public static final PartialModel CFL_LIGHT = block("fluorescent_strip/tube/cfl_light");

    private static PartialModel block(String path) {
        return PartialModel.of(PGSparky.asResource("block/" + path));
    }

    public static void init() {
    }
}
