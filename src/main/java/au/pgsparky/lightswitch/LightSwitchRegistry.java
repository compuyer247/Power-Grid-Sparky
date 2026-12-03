package au.pgsparky.lightswitch;

import au.pgsparky.PGSparky;
import au.pgsparky.registry.LegacyIds;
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

public final class LightSwitchRegistry {
    private LightSwitchRegistry() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PGSparky.MOD_ID);

    public static final DeferredBlock<LightSwitchBlock> LIGHT_SWITCH = BLOCKS.register("light_switch",
            () -> new LightSwitchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5f, 1f)
                    .sound(SoundType.STONE)
                    .noCollission()
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    public static final DeferredItem<BlockItem> LIGHT_SWITCH_ITEM = ITEMS.register("light_switch",
            () -> new BlockItem(LIGHT_SWITCH.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LightSwitchBlockEntity>> LIGHT_SWITCH_BE =
            BLOCK_ENTITIES.register("light_switch", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new LightSwitchBlockEntity(LightSwitchRegistry.LIGHT_SWITCH_BE.get(), pos, state),
                    LIGHT_SWITCH.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> CLICK_ON = sound("light_switch.on");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLICK_OFF = sound("light_switch.off");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(PGSparky.asResource(name)));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
    }
}
