package au.pgsparky.cabling;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CablingRegistry {
    private CablingRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, PGSparky.MOD_ID);

    public static final DeferredBlock<CableTrayBlock> CABLE_TRAY = BLOCKS.register("cable_tray",
            () -> new CableTrayBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f, 4f)
                    .sound(SoundType.CHAIN)
                    .noOcclusion()));

    public static final DeferredBlock<ConduitBlock> CONDUIT = BLOCKS.register("conduit",
            () -> new ConduitBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.5f, 1f)
                    .sound(SoundType.BAMBOO_WOOD)
                    .noOcclusion()));

    public static final DeferredBlock<ConduitEndBlock> CONDUIT_END = BLOCKS.register("conduit_end",
            () -> new ConduitEndBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.5f, 1f)
                    .sound(SoundType.BAMBOO_WOOD)
                    .noOcclusion()));

    public static final DeferredBlock<ConduitBlock> SWITCH_CONDUIT = BLOCKS.register("switch_conduit",
            () -> new ConduitBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.5f, 1f)
                    .sound(SoundType.BAMBOO_WOOD)
                    .noOcclusion(), true));

    public static final DeferredBlock<ConduitEndBlock> SWITCH_CONDUIT_END = BLOCKS.register("switch_conduit_end",
            () -> new ConduitEndBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.5f, 1f)
                    .sound(SoundType.BAMBOO_WOOD)
                    .noOcclusion(), true));

    public static final DeferredBlock<ConduitBoxBlock> CONDUIT_TERMINAL_BOX = BLOCKS.register("conduit_terminal_box",
            () -> new ConduitBoxBlock(conduitProperties(), false));
    public static final DeferredBlock<ConduitBoxBlock> SWITCH_CONDUIT_TERMINAL_BOX = BLOCKS.register("switch_conduit_terminal_box",
            () -> new ConduitBoxBlock(conduitProperties(), true));

    public static final DeferredBlock<CeilingTileConduitBlock> CEILING_TILE_CONDUIT = BLOCKS.register("ceiling_tile_conduit",
            () -> new CeilingTileConduitBlock(conduitProperties(), false, CablingRegistry.CONDUIT_ITEM));
    public static final DeferredBlock<CeilingTileConduitBlock> CEILING_TILE_SWITCH_CONDUIT = BLOCKS.register("ceiling_tile_switch_conduit",
            () -> new CeilingTileConduitBlock(conduitProperties(), true, CablingRegistry.SWITCH_CONDUIT_ITEM));

    public static final DeferredBlock<CeilingTileBoxBlock> CEILING_TILE_CONDUIT_TERMINAL_BOX = BLOCKS.register("ceiling_tile_conduit_terminal_box",
            () -> new CeilingTileBoxBlock(conduitProperties(), false, CablingRegistry.CONDUIT_TERMINAL_BOX_ITEM));
    public static final DeferredBlock<CeilingTileBoxBlock> CEILING_TILE_SWITCH_CONDUIT_TERMINAL_BOX = BLOCKS.register("ceiling_tile_switch_conduit_terminal_box",
            () -> new CeilingTileBoxBlock(conduitProperties(), true, CablingRegistry.SWITCH_CONDUIT_TERMINAL_BOX_ITEM));

    private static BlockBehaviour.Properties conduitProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(0.5f, 1f)
                .sound(SoundType.BAMBOO_WOOD)
                .noOcclusion();
    }

    public static final DeferredItem<BlockItem> CABLE_TRAY_ITEM = ITEMS.register("cable_tray",
            () -> new BlockItem(CABLE_TRAY.get(), new Item.Properties()));
    public static final DeferredItem<ConduitItem> CONDUIT_ITEM = ITEMS.register("conduit",
            () -> new ConduitItem(CONDUIT.get(), CEILING_TILE_CONDUIT, CEILING_TILE_CONDUIT, new Item.Properties()));
    public static final DeferredItem<BlockItem> CONDUIT_END_ITEM = ITEMS.register("conduit_end",
            () -> new BlockItem(CONDUIT_END.get(), new Item.Properties()));
    public static final DeferredItem<ConduitItem> SWITCH_CONDUIT_ITEM = ITEMS.register("switch_conduit",
            () -> new ConduitItem(SWITCH_CONDUIT.get(), CEILING_TILE_SWITCH_CONDUIT, CEILING_TILE_SWITCH_CONDUIT, new Item.Properties()));
    public static final DeferredItem<BlockItem> SWITCH_CONDUIT_END_ITEM = ITEMS.register("switch_conduit_end",
            () -> new BlockItem(SWITCH_CONDUIT_END.get(), new Item.Properties()));
    public static final DeferredItem<ConduitItem> CONDUIT_TERMINAL_BOX_ITEM = ITEMS.register("conduit_terminal_box",
            () -> new ConduitItem(CONDUIT_TERMINAL_BOX.get(), null, CEILING_TILE_CONDUIT_TERMINAL_BOX, new Item.Properties()));
    public static final DeferredItem<ConduitItem> SWITCH_CONDUIT_TERMINAL_BOX_ITEM = ITEMS.register("switch_conduit_terminal_box",
            () -> new ConduitItem(SWITCH_CONDUIT_TERMINAL_BOX.get(), null, CEILING_TILE_SWITCH_CONDUIT_TERMINAL_BOX, new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConduitBlockEntity>> CONDUIT_BE =
            BLOCK_ENTITIES.register("conduit", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new ConduitBlockEntity(CablingRegistry.CONDUIT_BE.get(), pos, state),
                    CONDUIT.get(), CONDUIT_END.get(), SWITCH_CONDUIT.get(), SWITCH_CONDUIT_END.get(),
                    CONDUIT_TERMINAL_BOX.get(), SWITCH_CONDUIT_TERMINAL_BOX.get(),
                    CEILING_TILE_CONDUIT.get(), CEILING_TILE_SWITCH_CONDUIT.get(),
                    CEILING_TILE_CONDUIT_TERMINAL_BOX.get(), CEILING_TILE_SWITCH_CONDUIT_TERMINAL_BOX.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<ConduitLinkEntity>> CONDUIT_LINK =
            ENTITY_TYPES.register("conduit_link", () -> EntityType.Builder.<ConduitLinkEntity>of(ConduitLinkEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(8)
                    .updateInterval(20)
                    .noSummon()
                    .fireImmune()
                    .build("conduit_link"));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITY_TYPES.register(modBus);

        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ConduitCords::register));
    }
}
