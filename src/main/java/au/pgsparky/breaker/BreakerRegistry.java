package au.pgsparky.breaker;

import au.pgsparky.PGSparky;
import au.pgsparky.switchboard.SwitchboardRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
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

import java.util.function.Supplier;

public final class BreakerRegistry {
    private BreakerRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RATING =
            COMPONENTS.registerComponentType("breaker_rating",
                    builder -> builder.persistent(Codec.intRange(1, 1000)).networkSynchronized(ByteBufCodecs.VAR_INT));

    private static final Supplier<BlockBehaviour.Properties> BOX_PROPERTIES = () -> BlockBehaviour.Properties.of()
            .mapColor(MapColor.SNOW)
            .strength(2f, 6f)
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK);

    public static final DeferredBlock<BreakerBoxBlock> SMALL_BREAKER_BOX = BLOCKS.register("small_breaker_box",
            () -> new BreakerBoxBlock(BOX_PROPERTIES.get()));
    public static final DeferredBlock<LargeBreakerBoxBlock> LARGE_BREAKER_BOX = BLOCKS.register("large_breaker_box",
            () -> new LargeBreakerBoxBlock(BOX_PROPERTIES.get()));

    public static final DeferredItem<BlockItem> SMALL_BREAKER_BOX_ITEM = ITEMS.register("small_breaker_box",
            () -> new BlockItem(SMALL_BREAKER_BOX.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> LARGE_BREAKER_BOX_ITEM = ITEMS.register("large_breaker_box",
            () -> new BlockItem(LARGE_BREAKER_BOX.get(), new Item.Properties()));
    public static final DeferredItem<CircuitBreakerItem> CIRCUIT_BREAKER = ITEMS.register("circuit_breaker",
            () -> new CircuitBreakerItem(new Item.Properties()));

    public static final DeferredItem<RcdItem> RCD = ITEMS.register("rcd",
            () -> new RcdItem(new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreakerBoxBlockEntity>> BREAKER_BOX_BE =
            BLOCK_ENTITIES.register("breaker_box", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new BreakerBoxBlockEntity(BreakerRegistry.BREAKER_BOX_BE.get(), pos, state),
                    SMALL_BREAKER_BOX.get(), LARGE_BREAKER_BOX.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreakerBoxProxyBlockEntity>> BREAKER_BOX_PROXY_BE =
            BLOCK_ENTITIES.register("breaker_box_terminals", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new BreakerBoxProxyBlockEntity(BreakerRegistry.BREAKER_BOX_PROXY_BE.get(), pos, state),
                    LARGE_BREAKER_BOX.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> ON = sound("breaker.on");

    public static final DeferredHolder<SoundEvent, SoundEvent> OFF = sound("breaker.off");

    public static final DeferredHolder<SoundEvent, SoundEvent> CLIP = sound("breaker.clip");

    public static final Supplier<SoundEvent> TRIP = () -> SwitchboardRegistry.TRIP.get();

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(PGSparky.asResource(name)));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SOUNDS.register(modBus);
    }
}
