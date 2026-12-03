package au.pgsparky.distribution;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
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

import java.util.function.Supplier;

public final class DistributionRegistry {
    private DistributionRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);

    private static final Supplier<BlockBehaviour.Properties> STEEL = () -> BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_LIGHT_GRAY)
            .strength(3f, 8f)
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK);

    public static final DeferredBlock<DistributionBoardBlock> DISTRIBUTION_BOARD = BLOCKS.register("power_distribution_board",
            () -> new DistributionBoardBlock(STEEL.get()));
    public static final DeferredBlock<MainShutoffBlock> MAIN_SHUTOFF = BLOCKS.register("main_shutoff_box",
            () -> new MainShutoffBlock(STEEL.get()));

    public static final DeferredItem<BlockItem> DISTRIBUTION_BOARD_ITEM = ITEMS.register("power_distribution_board",
            () -> new BlockItem(DISTRIBUTION_BOARD.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> MAIN_SHUTOFF_ITEM = ITEMS.register("main_shutoff_box",
            () -> new BlockItem(MAIN_SHUTOFF.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DistributionBoardBlockEntity>> DISTRIBUTION_BOARD_BE =
            BLOCK_ENTITIES.register("power_distribution_board", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new DistributionBoardBlockEntity(DistributionRegistry.DISTRIBUTION_BOARD_BE.get(), pos, state),
                    DISTRIBUTION_BOARD.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DistributionBoardProxyBlockEntity>> DISTRIBUTION_BOARD_PROXY_BE =
            BLOCK_ENTITIES.register("power_distribution_board_terminals", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new DistributionBoardProxyBlockEntity(DistributionRegistry.DISTRIBUTION_BOARD_PROXY_BE.get(), pos, state),
                    DISTRIBUTION_BOARD.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MainShutoffBlockEntity>> MAIN_SHUTOFF_BE =
            BLOCK_ENTITIES.register("main_shutoff_box", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new MainShutoffBlockEntity(DistributionRegistry.MAIN_SHUTOFF_BE.get(), pos, state),
                    MAIN_SHUTOFF.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MainShutoffProxyBlockEntity>> MAIN_SHUTOFF_PROXY_BE =
            BLOCK_ENTITIES.register("main_shutoff_box_terminals", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new MainShutoffProxyBlockEntity(DistributionRegistry.MAIN_SHUTOFF_PROXY_BE.get(), pos, state),
                    MAIN_SHUTOFF.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
