package au.pgsparky.emergency.block;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class EmergencyProperties {
   public static final EnumProperty<EmergencyStatus> STATUS = EnumProperty.create("status", EmergencyStatus.class);
   public static final BooleanProperty MAINTAINED = BooleanProperty.create("maintained");

   private EmergencyProperties() {
   }
}
