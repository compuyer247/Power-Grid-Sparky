package au.pgsparky.powerpoint;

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
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PowerPointRegistry {
    private PowerPointRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);

    public static final DeferredBlock<PowerPointBlock> POWER_POINT = BLOCKS.register("double_power_point",
            () -> new PowerPointBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5f, 1f)
                    .sound(SoundType.STONE)
                    .noCollission()
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<BlockItem> POWER_POINT_ITEM = ITEMS.register("double_power_point",
            () -> new BlockItem(POWER_POINT.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerPointBlockEntity>> POWER_POINT_BE =
            BLOCK_ENTITIES.register("double_power_point", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new PowerPointBlockEntity(PowerPointRegistry.POWER_POINT_BE.get(), pos, state),
                    POWER_POINT.get()).build(null));

    public static final DeferredBlock<HeavyDutyPowerPointBlock> HEAVY_DUTY_POWER_POINT = BLOCKS.register("heavy_duty_power_point",
            () -> new HeavyDutyPowerPointBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(1.5f, 4f)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<BlockItem> HEAVY_DUTY_POWER_POINT_ITEM = ITEMS.register("heavy_duty_power_point",
            () -> new BlockItem(HEAVY_DUTY_POWER_POINT.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeavyDutyPowerPointBlockEntity>> HEAVY_DUTY_POWER_POINT_BE =
            BLOCK_ENTITIES.register("heavy_duty_power_point", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new HeavyDutyPowerPointBlockEntity(PowerPointRegistry.HEAVY_DUTY_POWER_POINT_BE.get(), pos, state),
                    HEAVY_DUTY_POWER_POINT.get()).build(null));

    public static final DeferredBlock<HangingPowerPointBlock> HANGING_POWER_POINT = BLOCKS.register("hanging_power_point",
            () -> new HangingPowerPointBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.8f, 2f)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(HangingPowerPointBlock.LIT) ? 3 : 0)
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<HangingPowerPointItem> HANGING_POWER_POINT_ITEM = ITEMS.register("hanging_power_point",
            () -> new HangingPowerPointItem(HANGING_POWER_POINT.get(), new Item.Properties()));

    public static final DeferredBlock<HangingPowerPointDropBlock> HANGING_POWER_POINT_DROP = BLOCKS.register("hanging_power_point_drop",
            () -> new HangingPowerPointDropBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.8f, 2f)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .noLootTable()
                    .lightLevel(state -> state.getValue(HangingPowerPointBlock.LIT) ? 3 : 0)
                    .pushReaction(PushReaction.DESTROY)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HangingPowerPointDropBlockEntity>> HANGING_POWER_POINT_DROP_BE =
            BLOCK_ENTITIES.register("hanging_power_point_drop", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new HangingPowerPointDropBlockEntity(PowerPointRegistry.HANGING_POWER_POINT_DROP_BE.get(), pos, state),
                    HANGING_POWER_POINT_DROP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HangingPowerPointBlockEntity>> HANGING_POWER_POINT_BE =
            BLOCK_ENTITIES.register("hanging_power_point", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new HangingPowerPointBlockEntity(PowerPointRegistry.HANGING_POWER_POINT_BE.get(), pos, state),
                    HANGING_POWER_POINT.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);

        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(PowerPointCordHandler::register));
    }
}
