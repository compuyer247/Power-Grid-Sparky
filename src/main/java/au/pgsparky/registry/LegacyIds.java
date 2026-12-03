package au.pgsparky.registry;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LegacyIds {
    public static final String FLUORESCENT = "pgfluorescent";
    public static final String EMERGENCY = "powergrid_emergency";

    private LegacyIds() {}

    public static <T> void alias(DeferredRegister<T> register, String oldNamespace) {
        for (var holder : register.getEntries()) {
            ResourceLocation id = holder.getId();
            register.addAlias(ResourceLocation.fromNamespaceAndPath(oldNamespace, id.getPath()), id);
        }
    }
}
