package au.pgsparky.client;

import au.pgsparky.PGSparky;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

public final class FluorescentPartials {
    public static final PartialModel[] BATTEN_GLOW = pair("fluorescent_light/glow");

    public static final PartialModel[] BATTEN_CATHODES = pair("fluorescent_light/cathode_glow");
    public static final PartialModel[] TROFFER_GLOW = pair("ceiling_tile_fluorescent_light/glow");
    public static final PartialModel[] TROFFER_CATHODES = pair("ceiling_tile_fluorescent_light/cathode_glow");

    private static PartialModel[] pair(String path) {
        return new PartialModel[] {block(path + "_a"), block(path + "_b")};
    }

    private static PartialModel block(String path) {
        return PartialModel.of(PGSparky.asResource("block/" + path));
    }

    public static void init() {}

    private FluorescentPartials() {}
}
