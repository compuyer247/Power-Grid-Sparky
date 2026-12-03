package au.pgsparky;

import au.pgsparky.client.FluorescentFixtureRenderer;
import au.pgsparky.client.FluorescentPartials;
import au.pgsparky.client.FluorescentTooltips;
import au.pgsparky.registry.ModBlockEntities;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.client.HumManager;
import au.pgsparky.led.LedCeilingPanelBlockEntity;
import au.pgsparky.led.LedRegistry;
import au.pgsparky.switchboard.SwitchboardRegistry;
import au.pgsparky.emergency.client.EmergencyClient;
import au.pgsparky.switchboard.client.SwitchboardPartials;
import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.breaker.client.BreakerBoxRenderer;
import au.pgsparky.breaker.client.BreakerPartials;
import au.pgsparky.led.client.LedFixtureRenderer;
import au.pgsparky.meter.MeterRegistry;
import au.pgsparky.meter.client.SmartMeterRenderer;
import au.pgsparky.switchboard.client.SwitchboardRenderer;
import au.pgsparky.led.LedSurfacePanelBlockEntity;
import au.pgsparky.led.client.LedPanelRenderer;
import au.pgsparky.led.client.LedPartials;
import au.pgsparky.strip.client.StripFixtureRenderer;
import au.pgsparky.strip.client.StripPartials;
import au.pgsparky.strip.fixture.strip.FluorescentStripBlockEntity;
import au.pgsparky.strip.fixture.troffer.StripTrofferBlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.entity.NoopRenderer;
import au.pgsparky.cabling.CablingRegistry;
import au.pgsparky.fan.FanRegistry;
import au.pgsparky.distribution.DistributionRegistry;
import au.pgsparky.distribution.client.DistributionBoardRenderer;
import au.pgsparky.distribution.client.MainShutoffRenderer;
import au.pgsparky.pole.PoleRegistry;
import au.pgsparky.pole.client.StreetLightPartials;
import au.pgsparky.pole.client.StreetLightRenderer;
import au.pgsparky.fan.client.ExhaustFanRenderer;
import au.pgsparky.fan.client.FanPartials;
import au.pgsparky.block.FluorescentFixtureBlock;
import au.pgsparky.block.FluorescentFixtureBlockEntity;
import au.pgsparky.registry.ModBlocks;
import au.pgsparky.registry.ModItems;
import au.pgsparky.tube.TubeColors;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

@Mod(value = PGSparky.MOD_ID, dist = Dist.CLIENT)
public class PGSparkyClient {
    public PGSparkyClient(IEventBus modBus, ModContainer container) {
        FluorescentPartials.init();
        StripPartials.init();
        LedPartials.init();
        SwitchboardPartials.init();
        BreakerPartials.init();
        FanPartials.init();
        StreetLightPartials.init();
        SmartMeterRenderer.init();
        MainShutoffRenderer.init();
        DistributionBoardRenderer.init();

        EmergencyClient.init(modBus);

        com.simibubi.create.CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(PGSparky.asResource("light_ceiling_tile_solar"),
                model -> new com.simibubi.create.foundation.block.connected.CTModel(model,
                        new org.patryk3211.powergrid.general.ceilingtile.solar.CeilingTileSolarBlockCTBehaviour()));

        modBus.addListener(PGSparkyClient::registerRenderers);
        modBus.addListener(PGSparkyClient::clientSetup);
        modBus.addListener(PGSparkyClient::blockColors);
        modBus.addListener(PGSparkyClient::itemColors);

        NeoForge.EVENT_BUS.addListener(PGSparkyClient::onLevelUnload);

        NeoForge.EVENT_BUS.addListener(HumManager::onClientTick);
        NeoForge.EVENT_BUS.addListener(HumManager::onLogout);

        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(au.pgsparky.tile.TileRegistry.LIGHT_CEILING_TILE_LAMP_BE.get(),
                org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FIXTURE.get(), FluorescentFixtureRenderer::new);
        event.registerBlockEntityRenderer(StripRegistry.STRIP_LIGHT_BE.get(),
                ctx -> new StripFixtureRenderer<FluorescentStripBlockEntity>(ctx, 0f, false));

        event.registerBlockEntityRenderer(StripRegistry.STRIP_TROFFER_BE.get(),
                ctx -> new StripFixtureRenderer<StripTrofferBlockEntity>(ctx, -9f, true));
        event.registerBlockEntityRenderer(LedRegistry.LED_PANEL_BE.get(),
                ctx -> new LedPanelRenderer<LedSurfacePanelBlockEntity>(ctx, LedPartials.SURFACE));
        event.registerBlockEntityRenderer(LedRegistry.LED_CEILING_PANEL_BE.get(),
                ctx -> new LedPanelRenderer<LedCeilingPanelBlockEntity>(ctx, LedPartials.CEILING));
        event.registerBlockEntityRenderer(SwitchboardRegistry.SWITCHBOARD_BE.get(), SwitchboardRenderer::new);
        event.registerBlockEntityRenderer(BreakerRegistry.BREAKER_BOX_BE.get(), BreakerBoxRenderer::new);
        event.registerBlockEntityRenderer(DistributionRegistry.DISTRIBUTION_BOARD_BE.get(), DistributionBoardRenderer::new);
        event.registerBlockEntityRenderer(DistributionRegistry.MAIN_SHUTOFF_BE.get(), MainShutoffRenderer::new);
        event.registerBlockEntityRenderer(PoleRegistry.STREET_LIGHT_BE.get(), StreetLightRenderer::new);
        event.registerBlockEntityRenderer(LedRegistry.LED_FIXTURE_BE.get(), LedFixtureRenderer::new);
        event.registerBlockEntityRenderer(MeterRegistry.SMART_METER_BE.get(), SmartMeterRenderer::new);
        event.registerBlockEntityRenderer(FanRegistry.EXHAUST_FAN_BE.get(), ExhaustFanRenderer::new);

        event.registerEntityRenderer(CablingRegistry.CONDUIT_LINK.get(), NoopRenderer::new);
    }

    private static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> {
            if (level == null || pos == null || tint < 0 || tint > 1
                    || !(level.getBlockEntity(pos) instanceof FluorescentFixtureBlockEntity be))
                return -1;
            return 0xFF000000 | TubeColors.glass(be.tubeColor(tint), FluorescentFixtureBlock.lamp(state, tint).isLit());
        }, ModBlocks.FLUORESCENT_LIGHT.get(), ModBlocks.CEILING_FLUORESCENT_LIGHT.get());
    }

    private static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint == 1 ? 0xFF000000 | TubeColors.glass(TubeColors.get(stack), false) : -1,
                ModItems.FLUORESCENT_TUBE.get());
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(FluorescentTooltips::register);
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide())
            HumManager.stopAll();
    }
}
