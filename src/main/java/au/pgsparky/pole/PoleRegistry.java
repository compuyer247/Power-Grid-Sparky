package au.pgsparky.pole;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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

import java.util.EnumMap;
import java.util.Map;

public final class PoleRegistry {
    private PoleRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);

    public static final Map<PoleWood, DeferredBlock<UtilityPoleBlock>> POLES = new EnumMap<>(PoleWood.class);
    public static final Map<PoleWood, DeferredItem<BlockItem>> POLE_ITEMS = new EnumMap<>(PoleWood.class);

    static {
        for (PoleWood wood : PoleWood.values()) {
            DeferredBlock<UtilityPoleBlock> block = BLOCKS.register(wood.poleId(), () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .mapColor(wood.mapColor)
                        .strength(2f, 3f)
                        .sound(wood.sound)
                        .noOcclusion();
                if (wood.flammable)
                    properties.ignitedByLava();
                return new UtilityPoleBlock(wood, properties);
            });
            POLES.put(wood, block);
            POLE_ITEMS.put(wood, ITEMS.register(wood.poleId(), () -> new BlockItem(block.get(), new Item.Properties())));
        }
    }

    public static final DeferredItem<CrossarmItem> CROSSARM = ITEMS.register("crossarm",
            () -> new CrossarmItem(new Item.Properties(), false));

    public static final DeferredItem<CrossarmItem> SMALL_CROSSARM = ITEMS.register("small_crossarm",
            () -> new CrossarmItem(new Item.Properties(), true));

    public static final DeferredBlock<CrossarmEndBlock> CROSSARM_END = BLOCKS.register("crossarm_end",
            () -> new CrossarmEndBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2f, 3f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    private static BlockBehaviour.Properties lightProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(1.5f, 4f)
                .sound(SoundType.METAL)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    public static final DeferredBlock<StreetLightBlock> LED_STREET_LIGHT = BLOCKS.register("led_street_light",
            () -> new StreetLightBlock(StreetLightKind.LED, lightProperties()));
    public static final DeferredBlock<StreetLightBlock> SODIUM_STREET_LIGHT = BLOCKS.register("sodium_street_light",
            () -> new StreetLightBlock(StreetLightKind.SODIUM, lightProperties()));
    public static final DeferredBlock<PhotocellBlock> PHOTOCELL = BLOCKS.register("photocell",
            () -> new PhotocellBlock(lightProperties().strength(1f, 3f)));

    public static final DeferredItem<BlockItem> LED_STREET_LIGHT_ITEM = ITEMS.register("led_street_light",
            () -> new BlockItem(LED_STREET_LIGHT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> SODIUM_STREET_LIGHT_ITEM = ITEMS.register("sodium_street_light",
            () -> new BlockItem(SODIUM_STREET_LIGHT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PHOTOCELL_ITEM = ITEMS.register("photocell",
            () -> new BlockItem(PHOTOCELL.get(), new Item.Properties()));

    public static final DeferredBlock<PoleInsulatorRackBlock> INSULATOR_RACK = BLOCKS.register("insulator_rack",
            () -> new PoleInsulatorRackBlock(lightProperties()));

    public static final DeferredBlock<PoleCordBoxBlock> CORD_BOX = BLOCKS.register("cord_box",
            () -> new PoleCordBoxBlock(lightProperties()));

    public static final DeferredBlock<PoleTransformerBlock> POLE_TRANSFORMER = BLOCKS.register("pole_transformer",
            () -> new PoleTransformerBlock(lightProperties().strength(2.5f, 6f)));

    public static final DeferredBlock<TransformerPlatformBlock> TRANSFORMER_PLATFORM = BLOCKS.register("transformer_platform",
            () -> new TransformerPlatformBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5f, 6f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<BlockItem> INSULATOR_RACK_ITEM = ITEMS.register("insulator_rack",
            () -> new BlockItem(INSULATOR_RACK.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> CORD_BOX_ITEM = ITEMS.register("cord_box",
            () -> new BlockItem(CORD_BOX.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> POLE_TRANSFORMER_ITEM = ITEMS.register("pole_transformer",
            () -> new BlockItem(POLE_TRANSFORMER.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> TRANSFORMER_PLATFORM_ITEM = ITEMS.register("transformer_platform",
            () -> new BlockItem(TRANSFORMER_PLATFORM.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UtilityPoleBlockEntity>> UTILITY_POLE_BE =
            BLOCK_ENTITIES.register("utility_pole", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new UtilityPoleBlockEntity(PoleRegistry.UTILITY_POLE_BE.get(), pos, state),
                    java.util.stream.Stream.<Block>concat(POLES.values().stream().map(DeferredBlock::get),
                            java.util.stream.Stream.of(CROSSARM_END.get(), INSULATOR_RACK.get(), CORD_BOX.get())).toArray(Block[]::new)).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PoleTransformerBlockEntity>> POLE_TRANSFORMER_BE =
            BLOCK_ENTITIES.register("pole_transformer", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new PoleTransformerBlockEntity(PoleRegistry.POLE_TRANSFORMER_BE.get(), pos, state),
                    POLE_TRANSFORMER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StreetLightBlockEntity>> STREET_LIGHT_BE =
            BLOCK_ENTITIES.register("street_light", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new StreetLightBlockEntity(PoleRegistry.STREET_LIGHT_BE.get(), pos, state),
                    LED_STREET_LIGHT.get(), SODIUM_STREET_LIGHT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhotocellBlockEntity>> PHOTOCELL_BE =
            BLOCK_ENTITIES.register("photocell", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new PhotocellBlockEntity(PoleRegistry.PHOTOCELL_BE.get(), pos, state),
                    PHOTOCELL.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
