package au.pgsparky.audio.content;

import au.pgsparky.audio.GridAudio;
import au.pgsparky.registry.LegacyIds;
import au.pgsparky.audio.rack.ModuleType;
import au.pgsparky.audio.rack.RackModuleItem;
import au.pgsparky.audio.rack.ServerRackBlock;
import au.pgsparky.audio.rack.ServerRackBlockEntity;
import au.pgsparky.audio.rack.ServerRackTopBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.patryk3211.powergrid.electricity.wire.WireItem;

import java.util.EnumMap;
import java.util.Map;

public final class ModContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GridAudio.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GridAudio.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GridAudio.MOD_ID);

    private static BlockBehaviour.Properties equipment() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2f).sound(SoundType.METAL).noOcclusion();
    }

    public static final DeferredBlock<ServerRackBlock> SERVER_RACK =
            BLOCKS.register("server_rack", () -> new ServerRackBlock(equipment()));
    public static final DeferredBlock<ServerRackTopBlock> SERVER_RACK_TOP =
            BLOCKS.register("server_rack_top", () -> new ServerRackTopBlock(equipment().noLootTable()));
    public static final DeferredBlock<CeilingSpeakerBlock> CEILING_TILE_SPEAKER =
            BLOCKS.register("ceiling_tile_speaker", () -> new CeilingSpeakerBlock(equipment()));
    public static final DeferredBlock<PaMicBlock> PA_MIC =
            BLOCKS.register("pa_mic", () -> new PaMicBlock(equipment()));
    public static final DeferredBlock<PaSpeakerBlock> PA_SPEAKER =
            BLOCKS.register("pa_speaker", () -> new PaSpeakerBlock(equipment()));
    public static final DeferredBlock<WallSpeakerBlock> WALL_SPEAKER_100V =
            BLOCKS.register("wall_speaker_100v", () -> new WallSpeakerBlock(equipment(), WallSpeakerBlock.Kind.LINE_100V));
    public static final DeferredBlock<WallSpeakerBlock> WALL_SPEAKER_8OHM =
            BLOCKS.register("wall_speaker_8ohm", () -> new WallSpeakerBlock(equipment(), WallSpeakerBlock.Kind.EIGHT_OHM));
    public static final DeferredBlock<SubwooferBlock> SUBWOOFER =
            BLOCKS.register("subwoofer", () -> new SubwooferBlock(equipment()));
    public static final DeferredBlock<VolumeControlBlock> VOLUME_CONTROL_100V =
            BLOCKS.register("volume_control_100v", () -> new VolumeControlBlock(equipment().strength(1f).sound(SoundType.STONE)));

    public static final DeferredItem<BlockItem> SERVER_RACK_ITEM = ITEMS.registerSimpleBlockItem(SERVER_RACK);
    public static final DeferredItem<RackModuleItem> DEAS_COMMERCIAL_MODULE = module(ModuleType.DEAS);
    public static final DeferredItem<RackModuleItem> AUDIO_PLAYER_MODULE = module(ModuleType.AUDIO_PLAYER);
    public static final DeferredItem<RackModuleItem> MIXER_MODULE = module(ModuleType.MIXER);
    public static final DeferredItem<RackModuleItem> COMMERCIAL_AMP_MODULE = module(ModuleType.COMMERCIAL_AMP);
    public static final DeferredItem<RackModuleItem> COMMERCIAL_AMP_120_MODULE = module(ModuleType.COMMERCIAL_AMP_120);
    public static final DeferredItem<RackModuleItem> POWER_AMP_MODULE = module(ModuleType.POWER_AMP);
    public static final DeferredItem<RackModuleItem> EAS_MODULE = module(ModuleType.EAS);
    public static final DeferredItem<RackModuleItem> UPS_MODULE = module(ModuleType.UPS);
    public static final DeferredItem<RackModuleItem> EAS_ENCODER_MODULE = module(ModuleType.EAS_ENCODER);

    public static final DeferredItem<BlockItem> PA_MIC_ITEM = ITEMS.registerSimpleBlockItem(PA_MIC);
    public static final DeferredItem<BlockItem> PA_SPEAKER_ITEM = ITEMS.registerSimpleBlockItem(PA_SPEAKER);
    public static final DeferredItem<BlockItem> WALL_SPEAKER_100V_ITEM = ITEMS.registerSimpleBlockItem(WALL_SPEAKER_100V);
    public static final DeferredItem<BlockItem> WALL_SPEAKER_8OHM_ITEM = ITEMS.registerSimpleBlockItem(WALL_SPEAKER_8OHM);
    public static final DeferredItem<BlockItem> SUBWOOFER_ITEM = ITEMS.registerSimpleBlockItem(SUBWOOFER);
    public static final DeferredItem<BlockItem> VOLUME_CONTROL_100V_ITEM = ITEMS.registerSimpleBlockItem(VOLUME_CONTROL_100V);

    public static final DeferredItem<Item> CEILING_SPEAKER = ITEMS.registerSimpleItem("ceiling_speaker");

    public static final DeferredItem<Item> SPEAKER_DRIVER = ITEMS.registerSimpleItem("speaker_driver");

    public static final DeferredItem<WireItem> AUDIO_CABLE =
            ITEMS.register("audio_cable", () -> new WireItem(new Item.Properties()));

    public static final DeferredItem<WireItem> SPEAKER_WIRE =
            ITEMS.register("speaker_wire", () -> new WireItem(new Item.Properties()));

    private static DeferredItem<RackModuleItem> module(ModuleType type) {
        return ITEMS.register(type.id(), () -> new RackModuleItem(new Item.Properties().stacksTo(16), type));
    }

    public static java.util.Set<Item> audioItems() {
        java.util.Set<Item> items = new java.util.HashSet<>();
        for (var holder : ITEMS.getEntries())
            items.add(holder.get());
        return items;
    }

    public static Item moduleItem(ModuleType type) {
        Map<ModuleType, DeferredItem<RackModuleItem>> items = new EnumMap<>(ModuleType.class);
        items.put(ModuleType.DEAS, DEAS_COMMERCIAL_MODULE);
        items.put(ModuleType.AUDIO_PLAYER, AUDIO_PLAYER_MODULE);
        items.put(ModuleType.MIXER, MIXER_MODULE);
        items.put(ModuleType.COMMERCIAL_AMP, COMMERCIAL_AMP_MODULE);
        items.put(ModuleType.COMMERCIAL_AMP_120, COMMERCIAL_AMP_120_MODULE);
        items.put(ModuleType.POWER_AMP, POWER_AMP_MODULE);
        items.put(ModuleType.EAS, EAS_MODULE);
        items.put(ModuleType.UPS, UPS_MODULE);
        items.put(ModuleType.EAS_ENCODER, EAS_ENCODER_MODULE);
        return items.get(type).get();
    }

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ServerRackBlockEntity>> SERVER_RACK_BE =
            BLOCK_ENTITIES.register("server_rack", () -> BlockEntityType.Builder
                    .of((pos, state) -> new ServerRackBlockEntity(ModContent.SERVER_RACK_BE.get(), pos, state), SERVER_RACK.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeilingSpeakerBlockEntity>> CEILING_SPEAKER_BE =
            BLOCK_ENTITIES.register("ceiling_speaker", () -> BlockEntityType.Builder
                    .of((pos, state) -> new CeilingSpeakerBlockEntity(ModContent.CEILING_SPEAKER_BE.get(), pos, state), CEILING_TILE_SPEAKER.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PaMicBlockEntity>> PA_MIC_BE =
            BLOCK_ENTITIES.register("pa_mic", () -> BlockEntityType.Builder
                    .of((pos, state) -> new PaMicBlockEntity(ModContent.PA_MIC_BE.get(), pos, state), PA_MIC.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PaSpeakerBlockEntity>> PA_SPEAKER_BE =
            BLOCK_ENTITIES.register("pa_speaker", () -> BlockEntityType.Builder
                    .of((pos, state) -> new PaSpeakerBlockEntity(ModContent.PA_SPEAKER_BE.get(), pos, state), PA_SPEAKER.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WallSpeakerBlockEntity>> WALL_SPEAKER_BE =
            BLOCK_ENTITIES.register("wall_speaker", () -> BlockEntityType.Builder
                    .of((pos, state) -> new WallSpeakerBlockEntity(ModContent.WALL_SPEAKER_BE.get(), pos, state),
                            WALL_SPEAKER_100V.get(), WALL_SPEAKER_8OHM.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SubwooferBlockEntity>> SUBWOOFER_BE =
            BLOCK_ENTITIES.register("subwoofer", () -> BlockEntityType.Builder
                    .of((pos, state) -> new SubwooferBlockEntity(ModContent.SUBWOOFER_BE.get(), pos, state), SUBWOOFER.get())
                    .build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VolumeControlBlockEntity>> VOLUME_CONTROL_BE =
            BLOCK_ENTITIES.register("volume_control", () -> BlockEntityType.Builder
                    .of((pos, state) -> new VolumeControlBlockEntity(ModContent.VOLUME_CONTROL_BE.get(), pos, state), VOLUME_CONTROL_100V.get())
                    .build(null));

    public static void addToCreativeTab(CreativeModeTab.Output out) {
        out.accept(SERVER_RACK_ITEM.get());
        for (ModuleType type : ModuleType.values())
            out.accept(moduleItem(type));
        out.accept(PA_MIC_ITEM.get());
        out.accept(CEILING_SPEAKER.get());
        out.accept(WALL_SPEAKER_100V_ITEM.get());
        out.accept(WALL_SPEAKER_8OHM_ITEM.get());
        out.accept(VOLUME_CONTROL_100V_ITEM.get());
        out.accept(PA_SPEAKER_ITEM.get());
        out.accept(SUBWOOFER_ITEM.get());
        out.accept(SPEAKER_DRIVER.get());
        out.accept(AUDIO_CABLE.get());
        out.accept(SPEAKER_WIRE.get());
    }

    public static void register(IEventBus modBus) {
        LegacyIds.alias(BLOCKS, GridAudio.LEGACY_NAMESPACE);
        LegacyIds.alias(ITEMS, GridAudio.LEGACY_NAMESPACE);
        LegacyIds.alias(BLOCK_ENTITIES, GridAudio.LEGACY_NAMESPACE);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    private ModContent() {}
}
