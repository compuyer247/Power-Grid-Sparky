package au.pgsparky.registry;

import au.pgsparky.fan.FanRegistry;
import au.pgsparky.distribution.DistributionRegistry;
import au.pgsparky.pole.PoleRegistry;
import au.pgsparky.pole.PoleWood;

import au.pgsparky.PGSparky;
import au.pgsparky.emergency.registry.CautionBlocks;
import au.pgsparky.emergency.registry.EmergencyItems;
import au.pgsparky.breaker.BreakerRatings;
import au.pgsparky.breaker.BreakerRegistry;
import au.pgsparky.breaker.CircuitBreakerItem;
import au.pgsparky.cabling.CablingRegistry;
import au.pgsparky.led.LedRegistry;
import au.pgsparky.meter.MeterRegistry;
import au.pgsparky.powerpoint.PowerPointRegistry;
import au.pgsparky.tile.TileRegistry;
import au.pgsparky.strip.StripRegistry;
import au.pgsparky.switchboard.SwitchboardRegistry;
import au.pgsparky.lightswitch.LightSwitchRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SparkyCreativeTab {
    private SparkyCreativeTab() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PGSparky.MOD_ID);
    private static final ResourceLocation POWER_GRID_TAB = ResourceLocation.fromNamespaceAndPath("powergrid", "main");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + PGSparky.MOD_ID + ".main"))
                    .icon(() -> new ItemStack(SwitchboardRegistry.SWITCHBOARD_ITEM.get()))
                    .withTabsBefore(POWER_GRID_TAB)
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLUORESCENT_LIGHT.get());
                        output.accept(StripRegistry.STRIP_LIGHT_ITEM.get());
                        output.accept(LedRegistry.LED_PANEL_ITEM.get());
                        output.accept(LedRegistry.LED_DOWNLIGHT_ITEM.get());
                        output.accept(LedRegistry.LED_HIGH_BAY_ITEM.get());
                        output.accept(ModItems.FLUORESCENT_TUBE.get());
                        output.accept(ModItems.DEAD_FLUORESCENT_TUBE.get());
                        output.accept(SwitchboardRegistry.SWITCHBOARD_ITEM.get());
                        output.accept(LightSwitchRegistry.LIGHT_SWITCH_ITEM.get());
                        output.accept(PowerPointRegistry.POWER_POINT_ITEM.get());
                        output.accept(PowerPointRegistry.HEAVY_DUTY_POWER_POINT_ITEM.get());
                        output.accept(PowerPointRegistry.HANGING_POWER_POINT_ITEM.get());
                        output.accept(MeterRegistry.SMART_METER_ITEM.get());
                        output.accept(FanRegistry.EXHAUST_FAN_ITEM.get());
                        output.accept(TileRegistry.LIGHT_CEILING_TILE_ITEM.get());

                        output.accept(DistributionRegistry.MAIN_SHUTOFF_ITEM.get());
                        output.accept(DistributionRegistry.DISTRIBUTION_BOARD_ITEM.get());
                        output.accept(BreakerRegistry.SMALL_BREAKER_BOX_ITEM.get());
                        output.accept(BreakerRegistry.LARGE_BREAKER_BOX_ITEM.get());
                        for (int amps : BreakerRatings.AMPS)
                            output.accept(CircuitBreakerItem.of(amps));
                        output.accept(BreakerRegistry.RCD.get());

                        output.accept(CablingRegistry.CABLE_TRAY_ITEM.get());
                        output.accept(CablingRegistry.CONDUIT_ITEM.get());
                        output.accept(CablingRegistry.CONDUIT_END_ITEM.get());
                        output.accept(CablingRegistry.SWITCH_CONDUIT_ITEM.get());
                        output.accept(CablingRegistry.SWITCH_CONDUIT_END_ITEM.get());
                        output.accept(CablingRegistry.CONDUIT_TERMINAL_BOX_ITEM.get());
                        output.accept(CablingRegistry.SWITCH_CONDUIT_TERMINAL_BOX_ITEM.get());

                        for (PoleWood wood : PoleWood.values())
                            output.accept(PoleRegistry.POLE_ITEMS.get(wood).get());
                        output.accept(PoleRegistry.CROSSARM.get());
                        output.accept(PoleRegistry.SMALL_CROSSARM.get());
                        output.accept(PoleRegistry.LED_STREET_LIGHT_ITEM.get());
                        output.accept(PoleRegistry.SODIUM_STREET_LIGHT_ITEM.get());
                        output.accept(PoleRegistry.PHOTOCELL_ITEM.get());
                        output.accept(PoleRegistry.INSULATOR_RACK_ITEM.get());
                        output.accept(PoleRegistry.CORD_BOX_ITEM.get());
                        output.accept(PoleRegistry.POLE_TRANSFORMER_ITEM.get());
                        output.accept(PoleRegistry.TRANSFORMER_PLATFORM_ITEM.get());

                        output.accept(EmergencyItems.EXIT_SIGN.get());
                        output.accept(EmergencyItems.EMERGENCY_LIGHT.get());

                        output.accept(CautionBlocks.ORANGE_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.YELLOW_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.LIME_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.CYAN_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.LIGHT_BLUE_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.PINK_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.MAGENTA_CAUTION_CONCRETE.get());
                        output.accept(CautionBlocks.WHITE_CAUTION_CONCRETE.get());

                        au.pgsparky.audio.content.ModContent.addToCreativeTab(output);
                    })
                    .build());
}
