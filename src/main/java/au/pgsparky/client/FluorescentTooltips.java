package au.pgsparky.client;

import au.pgsparky.switchboard.SwitchboardBlockEntity;

import au.pgsparky.fan.ExhaustFanBlock;
import au.pgsparky.fan.FanRegistry;

import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.breaker.CircuitBreakerItem;
import au.pgsparky.item.FluorescentTubeItem;
import au.pgsparky.tile.TileRegistry;
import au.pgsparky.registry.ModItems;
import au.pgsparky.cabling.CablingRegistry;
import au.pgsparky.led.LedDownlightBlock;
import au.pgsparky.led.LedHighBayBlock;
import au.pgsparky.led.LedPanelBlockEntity;
import au.pgsparky.meter.MeterRegistry;
import au.pgsparky.powerpoint.PowerPointRegistry;
import au.pgsparky.led.LedRegistry;
import au.pgsparky.switchboard.SwitchboardRegistry;
import au.pgsparky.distribution.DistributionRegistry;
import au.pgsparky.distribution.MainShutoffBlockEntity;
import au.pgsparky.pole.PhotocellBlock;
import au.pgsparky.pole.PoleTransformerBlockEntity;
import au.pgsparky.pole.PoleRegistry;
import au.pgsparky.pole.PoleWood;
import au.pgsparky.pole.StreetLightBlock;
import au.pgsparky.pole.StreetLightKind;
import au.pgsparky.lightswitch.LightSwitchRegistry;
import au.pgsparky.strip.StripRegistry;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.world.item.Item;
import org.patryk3211.powergrid.electricity.info.Current;
import org.patryk3211.powergrid.electricity.info.ElectricPropertiesUtils;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Power;
import org.patryk3211.powergrid.electricity.info.Voltage;

public final class FluorescentTooltips {
    private static final IHaveElectricProperties FIXTURE_PROPERTIES = (stack, player, tooltip) ->
            Voltage.rated(FluorescentTubeItem.RATED_VOLTAGE, player, tooltip);

    private static final IHaveElectricProperties LED_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.rated(LedPanelBlockEntity.RATED_VOLTAGE, player, tooltip);
        Power.rated(LedPanelBlockEntity.RATED_POWER, player, tooltip);
    };

    private static final IHaveElectricProperties SWITCHBOARD_PROPERTIES = (stack, player, tooltip) ->
            Voltage.rated(SwitchboardBlockEntity.RATED_VOLTAGE, player, tooltip);

    private static final IHaveElectricProperties BREAKER_BOX_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.rated(240f, player, tooltip);
        Current.max(100f, player, tooltip);
    };

    private static final IHaveElectricProperties DISTRIBUTION_BOARD_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.rated(240f, player, tooltip);
        Current.max(MainShutoffBlockEntity.RATED_AMPS, player, tooltip);
    };

    private static final IHaveElectricProperties MAIN_SHUTOFF_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.max(MainShutoffBlockEntity.INPUT_VOLTS[MainShutoffBlockEntity.INPUT_VOLTS.length - 1], player, tooltip);
        Current.max(MainShutoffBlockEntity.RATED_AMPS, player, tooltip);
    };

    private static IHaveElectricProperties streetLight(StreetLightKind kind) {
        return (stack, player, tooltip) -> {
            Voltage.rated(StreetLightBlock.RATED_VOLTAGE, player, tooltip);
            Power.rated(kind.ratedPower, player, tooltip);
        };
    }

    private static final IHaveElectricProperties PHOTOCELL_PROPERTIES = (stack, player, tooltip) ->
            Power.max(PhotocellBlock.MAX_POWER, player, tooltip);

    private static final IHaveElectricProperties POLE_TRANSFORMER_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.max(PoleTransformerBlockEntity.LINE_VOLTS[PoleTransformerBlockEntity.LINE_VOLTS.length - 1], player, tooltip);
        Power.max(PoleTransformerBlockEntity.RATED_POWER, player, tooltip);
    };

    private static final IHaveElectricProperties BREAKER_PROPERTIES = (stack, player, tooltip) ->
            Current.max(CircuitBreakerItem.rating(stack), player, tooltip);

    private static IHaveElectricProperties ledFixture(float watts) {
        return (stack, player, tooltip) -> {
            Voltage.rated(LedPanelBlockEntity.RATED_VOLTAGE, player, tooltip);
            Power.rated(watts, player, tooltip);
        };
    }

    private static final IHaveElectricProperties METER_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.rated(240f, player, tooltip);
        Current.max(100f, player, tooltip);
    };

    private static final IHaveElectricProperties FAN_PROPERTIES = (stack, player, tooltip) -> {
        Voltage.rated(ExhaustFanBlock.RATED_VOLTAGE, player, tooltip);
        Power.rated(ExhaustFanBlock.RATED_POWER[1], player, tooltip);
    };

    public static void register() {
        register(ModItems.FLUORESCENT_LIGHT.get(), FIXTURE_PROPERTIES);
        register(ModItems.FLUORESCENT_TUBE.get(), ModItems.FLUORESCENT_TUBE.get());
        describe(ModItems.DEAD_FLUORESCENT_TUBE.get());

        register(StripRegistry.STRIP_LIGHT_ITEM.get(), FIXTURE_PROPERTIES);
        register(LedRegistry.LED_PANEL_ITEM.get(), LED_PROPERTIES);
        register(SwitchboardRegistry.SWITCHBOARD_ITEM.get(), SWITCHBOARD_PROPERTIES);
        register(LightSwitchRegistry.LIGHT_SWITCH_ITEM.get(), LightSwitchRegistry.LIGHT_SWITCH.get());
        describe(TileRegistry.LIGHT_CEILING_TILE_ITEM.get());
        register(LedRegistry.LED_DOWNLIGHT_ITEM.get(), ledFixture(LedDownlightBlock.RATED_POWER));
        register(LedRegistry.LED_HIGH_BAY_ITEM.get(), ledFixture(LedHighBayBlock.RATED_POWER));
        register(PowerPointRegistry.POWER_POINT_ITEM.get(), PowerPointRegistry.POWER_POINT.get());
        register(PowerPointRegistry.HEAVY_DUTY_POWER_POINT_ITEM.get(), PowerPointRegistry.HEAVY_DUTY_POWER_POINT.get());
        register(PowerPointRegistry.HANGING_POWER_POINT_ITEM.get(), PowerPointRegistry.HANGING_POWER_POINT.get());
        register(MeterRegistry.SMART_METER_ITEM.get(), METER_PROPERTIES);
        describe(CablingRegistry.CABLE_TRAY_ITEM.get());
        describe(CablingRegistry.CONDUIT_ITEM.get());
        describe(CablingRegistry.CONDUIT_END_ITEM.get());
        describe(CablingRegistry.SWITCH_CONDUIT_ITEM.get());
        describe(CablingRegistry.SWITCH_CONDUIT_END_ITEM.get());
        describe(CablingRegistry.CONDUIT_TERMINAL_BOX_ITEM.get());
        describe(CablingRegistry.SWITCH_CONDUIT_TERMINAL_BOX_ITEM.get());
        register(DistributionRegistry.MAIN_SHUTOFF_ITEM.get(), MAIN_SHUTOFF_PROPERTIES);
        register(DistributionRegistry.DISTRIBUTION_BOARD_ITEM.get(), DISTRIBUTION_BOARD_PROPERTIES);
        register(BreakerRegistry.SMALL_BREAKER_BOX_ITEM.get(), BREAKER_BOX_PROPERTIES);
        register(BreakerRegistry.LARGE_BREAKER_BOX_ITEM.get(), BREAKER_BOX_PROPERTIES);
        register(BreakerRegistry.CIRCUIT_BREAKER.get(), BREAKER_PROPERTIES);
        describe(BreakerRegistry.RCD.get());
        register(FanRegistry.EXHAUST_FAN_ITEM.get(), FAN_PROPERTIES);
        for (PoleWood wood : PoleWood.values())
            describe(PoleRegistry.POLE_ITEMS.get(wood).get());
        describe(PoleRegistry.CROSSARM.get());
        describe(PoleRegistry.SMALL_CROSSARM.get());
        register(PoleRegistry.LED_STREET_LIGHT_ITEM.get(), streetLight(StreetLightKind.LED));
        register(PoleRegistry.SODIUM_STREET_LIGHT_ITEM.get(), streetLight(StreetLightKind.SODIUM));
        register(PoleRegistry.PHOTOCELL_ITEM.get(), PHOTOCELL_PROPERTIES);
        describe(PoleRegistry.INSULATOR_RACK_ITEM.get());
        describe(PoleRegistry.CORD_BOX_ITEM.get());
        register(PoleRegistry.POLE_TRANSFORMER_ITEM.get(), POLE_TRANSFORMER_PROPERTIES);
        describe(PoleRegistry.TRANSFORMER_PLATFORM_ITEM.get());
    }

    private static void register(Item item, IHaveElectricProperties properties) {
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                .andThen(event -> ElectricPropertiesUtils.modify(properties, event.getItemStack(), event.getEntity(),
                        event.getFlags(), event.getToolTip())));
    }

    private static void describe(Item item) {
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
    }

    private FluorescentTooltips() {}
}
