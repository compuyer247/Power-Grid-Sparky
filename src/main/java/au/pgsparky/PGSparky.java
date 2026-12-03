package au.pgsparky;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.fan.FanRegistry;
import au.pgsparky.distribution.DistributionRegistry;
import au.pgsparky.pole.PoleRegistry;

import com.mojang.logging.LogUtils;
import au.pgsparky.config.SparkyConfig;
import au.pgsparky.event.CommonEvents;
import au.pgsparky.registry.ModBlockEntities;
import au.pgsparky.registry.ModBlocks;
import au.pgsparky.registry.ModItems;
import au.pgsparky.registry.ModSounds;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.event.CeilingTileFitting;
import au.pgsparky.tile.TileRegistry;
import au.pgsparky.tube.TubeColors;
import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.cabling.CablingRegistry;
import au.pgsparky.meter.MeterRegistry;
import au.pgsparky.powerpoint.PowerPointRegistry;
import au.pgsparky.led.LedRegistry;
import au.pgsparky.switchboard.SwitchboardRegistry;
import au.pgsparky.lightswitch.LightSwitchRegistry;
import au.pgsparky.emergency.EmergencyModule;
import au.pgsparky.registry.LegacyIds;
import au.pgsparky.registry.SparkyCreativeTab;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(PGSparky.MOD_ID)
public class PGSparky {
    public static final String MOD_ID = "pgsparky";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PGSparky(IEventBus modBus, ModContainer container) {
        LegacyIds.alias(ModBlocks.BLOCKS, LegacyIds.FLUORESCENT);
        LegacyIds.alias(ModItems.ITEMS, LegacyIds.FLUORESCENT);
        LegacyIds.alias(ModBlockEntities.BLOCK_ENTITY_TYPES, LegacyIds.FLUORESCENT);

        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModSounds.SOUND_EVENTS.register(modBus);
        TubeColors.register(modBus);

        StripRegistry.register(modBus);

        LedRegistry.register(modBus);
        SwitchboardRegistry.register(modBus);
        LightSwitchRegistry.register(modBus);
        TileRegistry.register(modBus);
        BreakerRegistry.register(modBus);

        DistributionRegistry.register(modBus);

        PoleRegistry.register(modBus);
        PowerPointRegistry.register(modBus);
        CablingRegistry.register(modBus);
        MeterRegistry.register(modBus);
        FanRegistry.register(modBus);

        EmergencyModule.register(modBus, container);

        GridAudio.register(modBus);
        SparkyCreativeTab.TABS.register(modBus);

        container.registerConfig(ModConfig.Type.SERVER, SparkyConfig.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, SparkyConfig.CLIENT_SPEC);

        NeoForge.EVENT_BUS.addListener(CommonEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(CommonEvents::onTakeOutDeadTube);
        NeoForge.EVENT_BUS.register(CeilingTileFitting.class);
    }

    public static ResourceLocation asResource(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
