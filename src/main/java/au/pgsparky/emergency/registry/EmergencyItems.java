package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import au.pgsparky.emergency.item.EmergencyBlockItem;
import au.pgsparky.emergency.item.EmergencyLightItem;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class EmergencyItems {
   public static final Items ITEMS = DeferredRegister.createItems(PGSparky.MOD_ID);
   public static final DeferredItem<EmergencyBlockItem> EXIT_SIGN = ITEMS.register(
      "exit_sign", () -> new EmergencyBlockItem((Block)EmergencyBlocks.EXIT_SIGN.get(), new Properties())
   );
   public static final DeferredItem<EmergencyLightItem> EMERGENCY_LIGHT = ITEMS.register(
      "emergency_light", () -> new EmergencyLightItem((Block)EmergencyBlocks.EMERGENCY_LIGHT.get(), new Properties())
   );

   private EmergencyItems() {
   }
}
