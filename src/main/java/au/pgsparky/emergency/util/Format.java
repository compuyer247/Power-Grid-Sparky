package au.pgsparky.emergency.util;

import java.util.Locale;

public final class Format {
   private Format() {
   }

   public static String number(double value) {
      return Math.abs(value - Math.rint(value)) < 1.0E-6 ? String.format(Locale.ROOT, "%d", (long)Math.rint(value)) : String.format(Locale.ROOT, "%.1f", value);
   }

   public static String duration(int totalSeconds) {
      int hours = totalSeconds / 3600;
      int minutes = totalSeconds % 3600 / 60;
      int seconds = totalSeconds % 60;
      return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds) : String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
   }

   public static String percent(double fraction) {
      return String.format(Locale.ROOT, "%d%%", (int)Math.floor(fraction * 100.0 + 1.0E-6));
   }
}
