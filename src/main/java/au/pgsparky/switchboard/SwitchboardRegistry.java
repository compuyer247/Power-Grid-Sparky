package au.pgsparky.switchboard;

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

public final class SwitchboardRegistry {
    private SwitchboardRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredBlock<SwitchboardBlock> SWITCHBOARD = BLOCKS.register("lighting_switchboard",
            () -> new SwitchboardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.5f, 6f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredItem<BlockItem> SWITCHBOARD_ITEM = ITEMS.register("lighting_switchboard",
            () -> new BlockItem(SWITCHBOARD.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SwitchboardBlockEntity>> SWITCHBOARD_BE =
            BLOCK_ENTITIES.register("lighting_switchboard", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new SwitchboardBlockEntity(SwitchboardRegistry.SWITCHBOARD_BE.get(), pos, state),
                    SWITCHBOARD.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> KNOB = sound("switchboard.knob");

    public static final DeferredHolder<SoundEvent, SoundEvent> MAIN_ON = sound("switchboard.main_on");

    public static final DeferredHolder<SoundEvent, SoundEvent> MAIN_OFF = sound("switchboard.main_off");

    public static final DeferredHolder<SoundEvent, SoundEvent> CONTACTOR_ON = sound("switchboard.contactor_on");

    public static final DeferredHolder<SoundEvent, SoundEvent> CONTACTOR_OFF = sound("switchboard.contactor_off");

    public static final DeferredHolder<SoundEvent, SoundEvent> TRIP = sound("switchboard.trip");

    public static final DeferredHolder<SoundEvent, SoundEvent> HUM = sound("switchboard.hum");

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
