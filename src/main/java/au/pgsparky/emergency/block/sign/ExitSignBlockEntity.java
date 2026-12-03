package au.pgsparky.emergency.block.sign;

import au.pgsparky.emergency.block.EmergencyBlockEntity;
import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ExitSignBlockEntity extends EmergencyBlockEntity {
   public ExitSignBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType<?>)EmergencyBlockEntities.EXIT_SIGN.get(), pos, state);
   }

   @Override
   protected EmergencyConfig.Device device() {
      return EmergencyConfig.Device.EXIT_SIGN;
   }

   @Override
   protected boolean lampLitOnMains() {
      return true;
   }

   @Override
   protected String goggleHeaderKey() {
      return "goggles.exit_sign";
   }
}
