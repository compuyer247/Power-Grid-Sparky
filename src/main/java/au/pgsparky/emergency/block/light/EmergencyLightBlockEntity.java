package au.pgsparky.emergency.block.light;

import au.pgsparky.emergency.block.EmergencyBlockEntity;
import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class EmergencyLightBlockEntity extends EmergencyBlockEntity {
   public EmergencyLightBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType<?>)EmergencyBlockEntities.EMERGENCY_LIGHT.get(), pos, state);
   }

   public boolean isMaintained() {
      BlockState state = this.getBlockState();
      return state.hasProperty(EmergencyLightBlock.MAINTAINED) && (Boolean)state.getValue(EmergencyLightBlock.MAINTAINED);
   }

   @Override
   protected EmergencyConfig.Device device() {
      return EmergencyConfig.Device.EMERGENCY_LIGHT;
   }

   @Override
   protected boolean lampLitOnMains() {
      return this.isMaintained();
   }

   @Override
   protected String goggleHeaderKey() {
      return "goggles.emergency_light";
   }

   @Override
   protected String batteryStatusKey() {
      return "status.emergency";
   }

   @Override
   protected void addGoggleDetails(List<Component> tooltip) {
      lang().translate("goggles.mode", new Object[0]).style(ChatFormatting.GRAY).forGoggles(tooltip);
      lang().translate(this.isMaintained() ? "mode.maintained" : "mode.non_maintained", new Object[0]).style(ChatFormatting.WHITE).forGoggles(tooltip, 1);
   }
}
