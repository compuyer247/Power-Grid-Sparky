package au.pgsparky.fan;

import au.pgsparky.PGSparky;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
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

public final class FanRegistry {
    private FanRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredBlock<ExhaustFanBlock> EXHAUST_FAN = BLOCKS.register("exhaust_fan",
            () -> new ExhaustFanBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.2f, 3f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredItem<ExhaustFanItem> EXHAUST_FAN_ITEM = ITEMS.register("exhaust_fan",
            () -> new ExhaustFanItem(EXHAUST_FAN.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExhaustFanBlockEntity>> EXHAUST_FAN_BE =
            BLOCK_ENTITIES.register("exhaust_fan", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new ExhaustFanBlockEntity(FanRegistry.EXHAUST_FAN_BE.get(), pos, state),
                    EXHAUST_FAN.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> WHIR = SOUNDS.register("fan.whir",
            () -> SoundEvent.createVariableRangeEvent(PGSparky.asResource("fan.whir")));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
    }
}
