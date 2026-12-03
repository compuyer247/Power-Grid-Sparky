package au.pgsparky.strip;

import au.pgsparky.registry.LegacyIds;

import au.pgsparky.PGSparky;
import au.pgsparky.strip.fixture.strip.FluorescentStripBlock;
import au.pgsparky.strip.fixture.strip.FluorescentStripBlockEntity;
import au.pgsparky.strip.fixture.troffer.StripTrofferBlock;
import au.pgsparky.strip.fixture.troffer.StripTrofferBlockEntity;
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

public final class StripRegistry {
    private StripRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredBlock<FluorescentStripBlock> STRIP_LIGHT = BLOCKS.register("fluorescent_strip",
            () -> new FluorescentStripBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.2f, 3f)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<StripTrofferBlock> STRIP_TROFFER = BLOCKS.register("fluorescent_strip_troffer",
            () -> new StripTrofferBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(1.0f, 3f)
                    .sound(SoundType.STONE)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> STRIP_LIGHT_ITEM = ITEMS.register("fluorescent_strip",
            () -> new BlockItem(STRIP_LIGHT.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluorescentStripBlockEntity>> STRIP_LIGHT_BE =
            BLOCK_ENTITIES.register("fluorescent_strip", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new FluorescentStripBlockEntity(StripRegistry.STRIP_LIGHT_BE.get(), pos, state),
                    STRIP_LIGHT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StripTrofferBlockEntity>> STRIP_TROFFER_BE =
            BLOCK_ENTITIES.register("fluorescent_strip_troffer", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new StripTrofferBlockEntity(StripRegistry.STRIP_TROFFER_BE.get(), pos, state),
                    STRIP_TROFFER.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_STARTER = sound("tube.starter");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_PING = sound("tube.ping");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_STRIKE = sound("tube.strike");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_FLICKER = sound("tube.flicker");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_OFF = sound("tube.off");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_POP = sound("tube.pop");

    public static final DeferredHolder<SoundEvent, SoundEvent> TUBE_HUM = sound("tube.hum");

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
