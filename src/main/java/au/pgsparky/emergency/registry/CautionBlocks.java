package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;

public class CautionBlocks {
   public static final Blocks BLOCKS = DeferredRegister.createBlocks(PGSparky.MOD_ID);
   public static final DeferredBlock<Block> YELLOW_CAUTION_CONCRETE = registerBlock(
      "yellow_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> CYAN_CAUTION_CONCRETE = registerBlock(
      "cyan_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> LIGHT_BLUE_CAUTION_CONCRETE = registerBlock(
      "light_blue_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> LIME_CAUTION_CONCRETE = registerBlock(
      "lime_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> MAGENTA_CAUTION_CONCRETE = registerBlock(
      "magenta_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> ORANGE_CAUTION_CONCRETE = registerBlock(
      "orange_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> PINK_CAUTION_CONCRETE = registerBlock(
      "pink_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );
   public static final DeferredBlock<Block> WHITE_CAUTION_CONCRETE = registerBlock(
      "white_caution_concrete",
      () -> new Block(Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(DyeColor.BLACK))
   );

   public static void registerBlock(IEventBus eventBus) {
      BLOCKS.register(eventBus);
   }

   private static <T extends Block> void registerBlockItem(String name, DeferredBlock<T> block) {
      EmergencyItems.ITEMS.register(name, () -> new BlockItem((Block)block.get(), new net.minecraft.world.item.Item.Properties()));
   }

   private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> block) {
      DeferredBlock<T> toReturn = BLOCKS.register(name, block);
      registerBlockItem(name, toReturn);
      return toReturn;
   }
}
