package au.pgsparky.emergency.compat;

import au.pgsparky.emergency.EmergencyModule;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.patryk3211.powergrid.equipment.portablebattery.BatteryUtils;
import org.patryk3211.powergrid.equipment.portablebattery.PortableBatteryItem;

public final class PortableBatteries {
   private static boolean warned;

   private PortableBatteries() {
   }

   public static boolean isPortableBattery(ItemStack stack) {
      return !stack.isEmpty() && stack.getItem() instanceof PortableBatteryItem;
   }

   public static float chargeFraction(ItemStack stack) {
      try {
         int max = BatteryUtils.getMaxCharge(stack);
         return max <= 0 ? 0.0F : Mth.clamp((float)BatteryUtils.getCurrentCharge(stack) / (float)max, 0.0F, 1.0F);
      } catch (RuntimeException var2) {
         if (!warned) {
            warned = true;
            EmergencyModule.LOGGER.debug("Could not read Portable Battery charge, assuming flat", var2);
         }

         return 0.0F;
      }
   }
}
