package au.pgsparky.emergency.block.sign;

import net.minecraft.util.StringRepresentable;

public enum SignMount implements StringRepresentable {
   WALL("wall"),
   CEILING("ceiling"),
   CHAIN("chain");

   private final String name;

   private SignMount(String name) {
      this.name = name;
   }

   public boolean isHanging() {
      return this != WALL;
   }

   public String getSerializedName() {
      return this.name;
   }
}
