package au.pgsparky.emergency.item;

import au.pgsparky.emergency.block.EmergencyBlockEntity;

import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyComponents;
import au.pgsparky.emergency.util.Format;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.block.Block;

public class EmergencyBlockItem extends BlockItem {
   public EmergencyBlockItem(Block block, Properties properties) {
      super(block, properties);
   }

   public static float getCharge(ItemStack stack) {
      return Mth.clamp((Float)stack.getOrDefault((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get(), 1.0F), 0.0F, 1.0F);
   }

   public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      super.appendHoverText(stack, context, tooltip, flag);
      float charge = getCharge(stack);
      ChatFormatting colour = charge >= 0.5F
         ? ChatFormatting.GREEN
         : ((double)charge >= EmergencyConfig.lowBatteryFraction() ? ChatFormatting.YELLOW : ChatFormatting.RED);
      tooltip.add(
         Component.translatable(EmergencyBlockEntity.LANG + ".tooltip.battery", new Object[]{Component.literal(Format.percent((double)charge)).withStyle(colour)})
            .withStyle(ChatFormatting.GRAY)
      );
   }

   public boolean isBarVisible(ItemStack stack) {
      return stack.has((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get()) && getCharge(stack) < 1.0F;
   }

   public int getBarWidth(ItemStack stack) {
      return Math.round(13.0F * getCharge(stack));
   }

   public int getBarColor(ItemStack stack) {
      return Mth.hsvToRgb(getCharge(stack) / 3.0F, 1.0F, 1.0F);
   }
}
