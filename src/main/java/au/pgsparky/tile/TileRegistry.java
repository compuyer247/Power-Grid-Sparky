package au.pgsparky.tile;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.patryk3211.powergrid.general.ceilingtile.junction.CeilingTileJunctionBlockEntity;
import org.patryk3211.powergrid.general.ceilingtile.lamp.CeilingTileLampBlockEntity;
import org.patryk3211.powergrid.general.ceilingtile.solar.CeilingTileSolarBlockEntity;
import org.patryk3211.powergrid.general.ceilingtile.wire.CeilingTileConnectorBlockEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TileRegistry {
    private TileRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);

    public static final DeferredBlock<LightCeilingTileBlock> LIGHT_CEILING_TILE = BLOCKS.register("light_ceiling_tile",
            () -> new LightCeilingTileBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.5f, 6f)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> LIGHT_CEILING_TILE_ITEM = ITEMS.register("light_ceiling_tile",
            () -> new BlockItem(LIGHT_CEILING_TILE.get(), new Item.Properties()));

    private static BlockBehaviour.Properties fitting() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .strength(1.5f, 6f)
                .sound(SoundType.STONE)
                .noOcclusion();
    }

    public static final DeferredBlock<LightCeilingTileJunctionBlock> LIGHT_CEILING_TILE_JUNCTION = BLOCKS.register("light_ceiling_tile_junction",
            () -> new LightCeilingTileJunctionBlock(fitting()));
    public static final DeferredBlock<LightCeilingTileLampBlock> LIGHT_CEILING_TILE_LAMP = BLOCKS.register("light_ceiling_tile_lamp",
            () -> new LightCeilingTileLampBlock(fitting()));
    public static final DeferredBlock<LightCeilingTileConnectorBlock> LIGHT_CEILING_TILE_CONNECTOR = BLOCKS.register("light_ceiling_tile_connector",
            () -> new LightCeilingTileConnectorBlock(fitting()));
    public static final DeferredBlock<LightCeilingTileSolarBlock> LIGHT_CEILING_TILE_SOLAR = BLOCKS.register("light_ceiling_tile_solar",
            () -> new LightCeilingTileSolarBlock(fitting()));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeilingTileJunctionBlockEntity>> LIGHT_CEILING_TILE_JUNCTION_BE =
            BLOCK_ENTITY_TYPES.register("light_ceiling_tile_junction", () -> BlockEntityType.Builder
                    .of((pos, state) -> new CeilingTileJunctionBlockEntity(TileRegistry.LIGHT_CEILING_TILE_JUNCTION_BE.get(), pos, state),
                            LIGHT_CEILING_TILE_JUNCTION.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeilingTileLampBlockEntity>> LIGHT_CEILING_TILE_LAMP_BE =
            BLOCK_ENTITY_TYPES.register("light_ceiling_tile_lamp", () -> BlockEntityType.Builder
                    .of((pos, state) -> new CeilingTileLampBlockEntity(TileRegistry.LIGHT_CEILING_TILE_LAMP_BE.get(), pos, state),
                            LIGHT_CEILING_TILE_LAMP.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeilingTileConnectorBlockEntity>> LIGHT_CEILING_TILE_CONNECTOR_BE =
            BLOCK_ENTITY_TYPES.register("light_ceiling_tile_connector", () -> BlockEntityType.Builder
                    .of((pos, state) -> new CeilingTileConnectorBlockEntity(TileRegistry.LIGHT_CEILING_TILE_CONNECTOR_BE.get(), pos, state),
                            LIGHT_CEILING_TILE_CONNECTOR.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeilingTileSolarBlockEntity>> LIGHT_CEILING_TILE_SOLAR_BE =
            BLOCK_ENTITY_TYPES.register("light_ceiling_tile_solar", () -> BlockEntityType.Builder
                    .of((pos, state) -> new CeilingTileSolarBlockEntity(TileRegistry.LIGHT_CEILING_TILE_SOLAR_BE.get(), pos, state),
                            LIGHT_CEILING_TILE_SOLAR.get())
                    .build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
    }
}
