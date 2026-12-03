package au.pgsparky.led;

import au.pgsparky.registry.LegacyIds;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LedRegistry {
    private LedRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredBlock<LedPanelBlock> LED_PANEL = BLOCKS.register("led_panel",
            () -> new LedPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.0f, 3f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<LedCeilingPanelBlock> LED_CEILING_PANEL = BLOCKS.register("led_ceiling_panel",
            () -> new LedCeilingPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.0f, 3f)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> LED_PANEL_ITEM = ITEMS.register("led_panel",
            () -> new BlockItem(LED_PANEL.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LedSurfacePanelBlockEntity>> LED_PANEL_BE =
            BLOCK_ENTITIES.register("led_panel", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new LedSurfacePanelBlockEntity(LedRegistry.LED_PANEL_BE.get(), pos, state),
                    LED_PANEL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LedCeilingPanelBlockEntity>> LED_CEILING_PANEL_BE =
            BLOCK_ENTITIES.register("led_ceiling_panel", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new LedCeilingPanelBlockEntity(LedRegistry.LED_CEILING_PANEL_BE.get(), pos, state),
                    LED_CEILING_PANEL.get()).build(null));

    public static final DeferredBlock<LedDownlightBlock> LED_DOWNLIGHT = BLOCKS.register("led_downlight",
            () -> new LedDownlightBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.0f, 3f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<CeilingTileLedDownlightBlock> CEILING_TILE_LED_DOWNLIGHT = BLOCKS.register("ceiling_tile_led_downlight",
            () -> new CeilingTileLedDownlightBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.0f, 3f)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final DeferredBlock<LedHighBayBlock> LED_HIGH_BAY = BLOCKS.register("led_high_bay",
            () -> new LedHighBayBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f, 3f)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<LedDownlightItem> LED_DOWNLIGHT_ITEM = ITEMS.register("led_downlight",
            () -> new LedDownlightItem(LED_DOWNLIGHT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> LED_HIGH_BAY_ITEM = ITEMS.register("led_high_bay",
            () -> new BlockItem(LED_HIGH_BAY.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LedFixtureBlockEntity>> LED_FIXTURE_BE =
            BLOCK_ENTITIES.register("led_fixture", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new LedFixtureBlockEntity(LedRegistry.LED_FIXTURE_BE.get(), pos, state),
                    LED_DOWNLIGHT.get(), CEILING_TILE_LED_DOWNLIGHT.get(), LED_HIGH_BAY.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> LED_CLICK = sound("led.click");

    public static final DeferredHolder<SoundEvent, SoundEvent> LED_FAULT = sound("led.fault");

    public static final DeferredHolder<SoundEvent, SoundEvent> LED_WHINE = sound("led.whine");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(PGSparky.asResource(name)));
    }

    public static void register(IEventBus modBus) {
        LegacyIds.alias(BLOCKS, LegacyIds.FLUORESCENT);
        LegacyIds.alias(ITEMS, LegacyIds.FLUORESCENT);
        LegacyIds.alias(BLOCK_ENTITIES, LegacyIds.FLUORESCENT);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
    }
}
