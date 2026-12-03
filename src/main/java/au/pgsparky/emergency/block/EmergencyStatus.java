package au.pgsparky.emergency.block;

import net.minecraft.util.StringRepresentable;

public enum EmergencyStatus implements StringRepresentable {
   OFF("off"),
   MAINS("mains"),
   BATTERY("battery"),
   LOW("low");

   private final String name;

   private EmergencyStatus(String name) {
      this.name = name;
   }

   public String getSerializedName() {
      return this.name;
   }
}
