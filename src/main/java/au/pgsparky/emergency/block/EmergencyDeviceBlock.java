package au.pgsparky.emergency.block;

import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.util.Format;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.patryk3211.powergrid.electricity.base.ElectricBlock;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;
import org.patryk3211.powergrid.electricity.info.Power;

public abstract class EmergencyDeviceBlock<T extends EmergencyBlockEntity> extends ElectricBlock implements IBE<T>, IHaveElectricProperties {
   protected static final Component ACTIVE = key("terminal.active").withStyle(ChatFormatting.RED);
   protected static final Component NEUTRAL = key("terminal.neutral").withStyle(ChatFormatting.BLUE);

   protected EmergencyDeviceBlock(Properties properties) {
      super(properties);
   }

   protected abstract EmergencyConfig.Device device();

   protected boolean hasMaintainedMode() {
      return false;
   }

   protected static MutableComponent key(String key, Object... args) {
      return Component.translatable(EmergencyBlockEntity.LANG + "." + key, args);
   }

   protected boolean hasAnalogOutputSignal(BlockState state) {
      return true;
   }

   protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
      return this.getBlockEntityOptional(level, pos).map(EmergencyBlockEntity::comparatorLevel).orElse(0);
   }

   protected boolean isPathfindable(BlockState state, PathComputationType type) {
      return false;
   }

   public void appendProperties(ItemStack stack, Player player, List<Component> tooltip) {
      EmergencyConfig.Device device = this.device();
      tooltip.add(key("tooltip.input_voltage").withStyle(ChatFormatting.GRAY));
      tooltip.add(
         Component.literal(
               String.format(Locale.ROOT, " %s - %s V", Format.number(EmergencyConfig.minInputVoltage()), Format.number(EmergencyConfig.maxInputVoltage()))
            )
            .withStyle(ChatFormatting.DARK_AQUA)
      );
      if (this.hasMaintainedMode()) {
         Power.rated((float)EmergencyConfig.standbyPower(device), player, tooltip);
         tooltip.add(key("tooltip.maintained_power").withStyle(ChatFormatting.GRAY));
         tooltip.add(Component.literal(String.format(Locale.ROOT, " +%s W", Format.number(EmergencyConfig.lampPower(device)))).withStyle(ChatFormatting.YELLOW));
      } else {
         Power.rated((float)(EmergencyConfig.standbyPower(device) + EmergencyConfig.lampPower(device)), player, tooltip);
      }

      tooltip.add(key("tooltip.charging_power").withStyle(ChatFormatting.GRAY));
      tooltip.add(
         Component.literal(String.format(Locale.ROOT, " +%s W", Format.number(EmergencyConfig.chargingPower(device)))).withStyle(ChatFormatting.YELLOW)
      );
      Power.max((float)EmergencyConfig.maxPower(), player, tooltip);
      tooltip.add(key("tooltip.backup_time").withStyle(ChatFormatting.GRAY));
      tooltip.add(Component.literal(" " + Format.duration(EmergencyConfig.emergencyTicks(device) / 20)).withStyle(ChatFormatting.AQUA));
   }
}
