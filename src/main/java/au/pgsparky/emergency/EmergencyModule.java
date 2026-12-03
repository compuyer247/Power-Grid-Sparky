package au.pgsparky.emergency;

import au.pgsparky.registry.LegacyIds;

import au.pgsparky.PGSparky;
import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.CautionBlocks;
import au.pgsparky.emergency.registry.EmergencyBlockEntities;
import au.pgsparky.emergency.registry.EmergencyBlocks;
import au.pgsparky.emergency.registry.EmergencyComponents;
import au.pgsparky.emergency.registry.EmergencyItems;
import au.pgsparky.emergency.registry.EmergencyRecipes;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

public final class EmergencyModule {
    public static final Logger LOGGER = LogUtils.getLogger();

    private EmergencyModule() {}

    public static void register(IEventBus modBus, ModContainer container) {
        EmergencyBlocks.BLOCKS.register(modBus);
        EmergencyItems.ITEMS.register(modBus);
        EmergencyBlockEntities.BLOCK_ENTITIES.register(modBus);
        EmergencyComponents.COMPONENTS.register(modBus);
        EmergencyRecipes.SERIALIZERS.register(modBus);
        CautionBlocks.BLOCKS.register(modBus);

        container.registerConfig(ModConfig.Type.SERVER, EmergencyConfig.SPEC, PGSparky.MOD_ID + "-emergency-server.toml");

        LegacyIds.alias(EmergencyBlocks.BLOCKS, LegacyIds.EMERGENCY);
        LegacyIds.alias(CautionBlocks.BLOCKS, LegacyIds.EMERGENCY);
        LegacyIds.alias(EmergencyItems.ITEMS, LegacyIds.EMERGENCY);
        LegacyIds.alias(EmergencyBlockEntities.BLOCK_ENTITIES, LegacyIds.EMERGENCY);
        LegacyIds.alias(EmergencyComponents.COMPONENTS, LegacyIds.EMERGENCY);
    }
}
