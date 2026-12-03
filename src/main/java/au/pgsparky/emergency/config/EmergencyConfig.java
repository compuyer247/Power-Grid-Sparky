package au.pgsparky.emergency.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import org.jetbrains.annotations.Nullable;

public final class EmergencyConfig {
   public static final ModConfigSpec SPEC;
   private static final DoubleValue MIN_INPUT_VOLTAGE;
   private static final DoubleValue MAX_INPUT_VOLTAGE;
   private static final DoubleValue MAX_POWER;
   private static final DoubleValue THERMAL_MASS;
   private static final EmergencyConfig.DeviceValues EXIT_SIGN;
   private static final EmergencyConfig.DeviceValues EMERGENCY_LIGHT;
   private static final IntValue LOW_BATTERY_PERCENT;
   private static final IntValue FLICKER_SECONDS;

   private EmergencyConfig() {
   }

   private static <T> T get(ConfigValue<T> value) {
      return (T)(SPEC.isLoaded() ? value.get() : value.getDefault());
   }

   private static EmergencyConfig.DeviceValues values(EmergencyConfig.Device device) {
      return device == EmergencyConfig.Device.EXIT_SIGN ? EXIT_SIGN : EMERGENCY_LIGHT;
   }

   public static double minInputVoltage() {
      return get(MIN_INPUT_VOLTAGE);
   }

   public static double maxInputVoltage() {
      return Math.max(get(MAX_INPUT_VOLTAGE), minInputVoltage() + 1.0);
   }

   public static double maxPower() {
      return get(MAX_POWER);
   }

   public static double thermalMass() {
      return get(THERMAL_MASS);
   }

   public static double standbyPower(EmergencyConfig.Device device) {
      DoubleValue value = values(device).standbyPower();
      return value == null ? 0.0 : get(value);
   }

   public static double lampPower(EmergencyConfig.Device device) {
      return get(values(device).lampPower());
   }

   public static double chargingPower(EmergencyConfig.Device device) {
      return get(values(device).chargingPower());
   }

   public static int emergencyTicks(EmergencyConfig.Device device) {
      return get(values(device).emergencySeconds()) * 20;
   }

   public static int rechargeTicks(EmergencyConfig.Device device) {
      return get(values(device).rechargeSeconds()) * 20;
   }

   public static double lowBatteryFraction() {
      return (double)get(LOW_BATTERY_PERCENT).intValue() / 100.0;
   }

   public static int flickerTicks() {
      return get(FLICKER_SECONDS) * 20;
   }

   static {
      Builder builder = new Builder();
      builder.comment(
            new String[]{
               "How the exit signs and emergency lights behave on a Power Grid circuit.",
               "Their power supplies regulate over a wide input range, so they work on both 120 V and 240 V networks."
            }
         )
         .push("electrical");
      MIN_INPUT_VOLTAGE = builder.comment("[in Volts] Below this voltage the mains counts as failed and the device switches to its battery.")
         .defineInRange("minimumInputVoltage", 90.0, 1.0, 1000000.0);
      MAX_INPUT_VOLTAGE = builder.comment(
            new String[]{
               "[in Volts] Above this voltage the power supply stops regulating, the device draws more and more",
               "power and eventually overheats like any other Power Grid device."
            }
         )
         .defineInRange("maximumInputVoltage", 264.0, 2.0, 1000000.0);
      MAX_POWER = builder.comment("[in Watts] Power a device can dissipate before it overheats (uses Power Grid's overheating rules).")
         .defineInRange("maximumPower", 15.0, 0.1, 1000000.0);
      THERMAL_MASS = builder.comment("Energy needed to heat a device up by one degree. Higher values tolerate short overloads better.")
         .defineInRange("thermalMass", 0.5, 0.01, 1000.0);
      builder.pop();
      builder.comment("Emergency exit signs. They stay lit all the time (maintained).").push("exit_sign");
      EXIT_SIGN = new EmergencyConfig.DeviceValues(
         null,
         builder.comment("[in Watts] Power drawn while the sign is lit from the mains.").defineInRange("lampPower", 3.0, 0.01, 100000.0),
         builder.comment("[in Watts] Extra power drawn while the internal battery is recharging.").defineInRange("chargingPower", 5.0, 0.0, 100000.0),
         builder.comment(
               new String[]{
                  "[in seconds] How long a full battery keeps the sign lit after the power fails.",
                  "Real Australian emergency lighting is typically rated for 90 minutes or more (5400)."
               }
            )
            .defineInRange("emergencyDurationSeconds", 300, 1, 1000000),
         builder.comment("[in seconds] How long the sign needs on mains power to recharge a flat battery.").defineInRange("rechargeSeconds", 600, 1, 1000000)
      );
      builder.pop();
      builder.comment(
            new String[]{
               "Emergency lights. In their default non-maintained mode they stay dark while the power is on",
               "and only light up when it fails. A wrench switches a light to maintained mode (always on)."
            }
         )
         .push("emergency_light");
      EMERGENCY_LIGHT = new EmergencyConfig.DeviceValues(
         builder.comment("[in Watts] Power drawn on mains while the lamp is off (charger and electronics).").defineInRange("standbyPower", 1.0, 0.01, 100000.0),
         builder.comment("[in Watts] Extra power drawn while the lamp is lit from the mains (maintained mode).").defineInRange("lampPower", 3.0, 0.0, 100000.0),
         builder.comment("[in Watts] Extra power drawn while the internal battery is recharging.").defineInRange("chargingPower", 5.0, 0.0, 100000.0),
         builder.comment(
               new String[]{
                  "[in seconds] How long a full battery keeps the light on after the power fails.",
                  "Real Australian emergency lighting is typically rated for 90 minutes or more (5400)."
               }
            )
            .defineInRange("emergencyDurationSeconds", 300, 1, 1000000),
         builder.comment("[in seconds] How long the light needs on mains power to recharge a flat battery.").defineInRange("rechargeSeconds", 600, 1, 1000000)
      );
      builder.pop();
      builder.comment("Battery behaviour shared by every device.").push("battery");
      LOW_BATTERY_PERCENT = builder.comment("[in %] Below this charge a device running on battery dims.").defineInRange("lowBatteryPercent", 15, 0, 100);
      FLICKER_SECONDS = builder.comment("[in seconds] How long a device flickers right before its battery dies. 0 disables flickering.")
         .defineInRange("flickerSeconds", 5, 0, 600);
      builder.pop();
      SPEC = builder.build();
   }

   public static enum Device {
      EXIT_SIGN,
      EMERGENCY_LIGHT;
   }

   private static record DeviceValues(
      @Nullable DoubleValue standbyPower, DoubleValue lampPower, DoubleValue chargingPower, IntValue emergencySeconds, IntValue rechargeSeconds
   ) {
   }
}
