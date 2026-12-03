package au.pgsparky.emergency.block.light;

import au.pgsparky.emergency.block.EmergencyDeviceBlock;
import au.pgsparky.emergency.block.EmergencyProperties;
import au.pgsparky.emergency.block.EmergencyStatus;
import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyBlockEntities;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public abstract class EmergencyLightBlock extends EmergencyDeviceBlock<EmergencyLightBlockEntity> {
   public static final EnumProperty<EmergencyStatus> STATUS = EmergencyProperties.STATUS;
   public static final BooleanProperty MAINTAINED = EmergencyProperties.MAINTAINED;

   protected EmergencyLightBlock(Properties properties) {
      super(properties);
      this.registerDefaultState((BlockState)((BlockState)this.defaultBlockState().setValue(STATUS, EmergencyStatus.OFF)).setValue(MAINTAINED, false));
   }

   protected static TerminalBoundingBox[] terminals(double[] active, double[] neutral) {
      return new TerminalBoundingBox[]{
         new TerminalBoundingBox(ACTIVE, active[0], active[1], active[2], active[3], active[4], active[5]).withColor(16726843),
         new TerminalBoundingBox(NEUTRAL, neutral[0], neutral[1], neutral[2], neutral[3], neutral[4], neutral[5]).withColor(3899647)
      };
   }

   public static boolean isLampLit(BlockState state) {
      return switch ((EmergencyStatus)state.getValue(STATUS)) {
         case MAINS -> state.getValue(MAINTAINED);
         case BATTERY, LOW -> true;
         case OFF -> false;
      };
   }

   public static int lightLevel(BlockState state) {
      if (!isLampLit(state)) {
         return 0;
      } else {
         return state.getValue(STATUS) == EmergencyStatus.LOW ? 8 : 15;
      }
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      super.createBlockStateDefinition(builder);
      builder.add(new Property[]{STATUS, MAINTAINED});
   }

   @Override
   protected EmergencyConfig.Device device() {
      return EmergencyConfig.Device.EMERGENCY_LIGHT;
   }

   @Override
   protected boolean hasMaintainedMode() {
      return true;
   }

   public InteractionResult onWrenched(BlockState state, UseOnContext context) {
      Level level = context.getLevel();
      BlockPos pos = context.getClickedPos();
      if (!level.isClientSide) {
         boolean maintained = !(Boolean)state.getValue(MAINTAINED);
         level.setBlock(pos, (BlockState)state.setValue(MAINTAINED, maintained), 3);
         IWrenchable.playRotateSound(level, pos);
         Player player = context.getPlayer();
         if (player != null) {
            player.displayClientMessage(key(maintained ? "message.maintained" : "message.non_maintained", new Object[0]), true);
         }
      }

      return InteractionResult.SUCCESS;
   }

   public Class<EmergencyLightBlockEntity> getBlockEntityClass() {
      return EmergencyLightBlockEntity.class;
   }

   public BlockEntityType<? extends EmergencyLightBlockEntity> getBlockEntityType() {
      return (BlockEntityType<? extends EmergencyLightBlockEntity>)EmergencyBlockEntities.EMERGENCY_LIGHT.get();
   }
}
