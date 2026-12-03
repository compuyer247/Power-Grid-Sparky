package au.pgsparky.emergency.block.sign;

import net.minecraft.util.StringRepresentable;

public enum SignLegend implements StringRepresentable {
   MAN_RIGHT("man_right"),
   MAN_LEFT("man_left"),
   ARROW_RIGHT("arrow_right"),
   ARROW_LEFT("arrow_left"),
   ARROW_DOWN("arrow_down");

   private final String name;

   private SignLegend(String name) {
      this.name = name;
   }

   public SignLegend mirrored() {
      return switch (this) {
         case MAN_RIGHT -> MAN_LEFT;
         case MAN_LEFT -> MAN_RIGHT;
         case ARROW_RIGHT -> ARROW_LEFT;
         case ARROW_LEFT -> ARROW_RIGHT;
         case ARROW_DOWN -> ARROW_DOWN;
      };
   }

   public SignLegend next() {
      SignLegend[] values = values();
      return values[(this.ordinal() + 1) % values.length];
   }

   public String getSerializedName() {
      return this.name;
   }
}
