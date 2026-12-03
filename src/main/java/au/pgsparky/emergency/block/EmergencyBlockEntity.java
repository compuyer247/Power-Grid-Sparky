package au.pgsparky.emergency.block;

import au.pgsparky.PGSparky;

import au.pgsparky.emergency.config.EmergencyConfig;
import au.pgsparky.emergency.registry.EmergencyComponents;
import au.pgsparky.emergency.util.Format;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import java.util.List;
import java.util.Locale;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponentMap.Builder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;

public abstract class EmergencyBlockEntity extends ElectricBlockEntity implements IHaveGoggleInformation {
   public static final String LANG = PGSparky.MOD_ID + ".emergency";
   private static final int MAINS_LOSS_DEBOUNCE_TICKS = 5;
   private static final double MAINS_HYSTERESIS = 0.95;
   private static final int SYNC_INTERVAL_TICKS = 10;
   private static final double MIN_LOAD_WATTS = 0.01;
   private ElectricWire supply;
   private double charge = 1.0;
   private boolean mains;
   private boolean commissioned;
   private boolean charging;
   private double voltage;
   private int mainsLostTicks;
   private boolean flickerDark;
   private int flickerTimer;
   private double syncedCharge = -1.0;
   private double syncedVoltage = -1.0;
   private boolean syncedCharging;
   private boolean forceSync;
   private int syncCooldown;
   private int lastComparatorLevel = -1;

   protected EmergencyBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
      super(type, pos, state);
   }

   protected abstract EmergencyConfig.Device device();

   protected abstract boolean lampLitOnMains();

   protected abstract String goggleHeaderKey();

   protected String batteryStatusKey() {
      return "status.battery";
   }

   protected void addGoggleDetails(List<Component> tooltip) {
   }

   public void buildCircuit(CircuitBuilder builder) {
      builder.setTerminalCount(2);
      this.supply = builder.connect((float)regulatedResistance(this.device(), 0.0, false, true), builder.terminalNode(0), builder.terminalNode(1));
   }

   @Nullable
   public ThermalBehaviour specifyThermalBehaviour() {
      return ThermalBehaviour.forMaxPower(this, (float)EmergencyConfig.thermalMass(), (float)EmergencyConfig.maxPower());
   }

   public boolean isNoisy() {
      return false;
   }

   private static double targetPower(EmergencyConfig.Device device, boolean charging, boolean lampOnMains) {
      double power = EmergencyConfig.standbyPower(device)
         + (lampOnMains ? EmergencyConfig.lampPower(device) : 0.0)
         + (charging ? EmergencyConfig.chargingPower(device) : 0.0);
      return Math.max(power, 0.01);
   }

   private static double regulatedResistance(EmergencyConfig.Device device, double inputVoltage, boolean charging, boolean lampOnMains) {
      double max = EmergencyConfig.maxInputVoltage();
      if (inputVoltage > max) {
         return max * max / targetPower(device, true, true);
      } else {
         double regulated = Math.max(inputVoltage, EmergencyConfig.minInputVoltage());
         return regulated * regulated / targetPower(device, charging, lampOnMains);
      }
   }

   public void electricalTick() {
      super.electricalTick();
      if (this.level != null && this.supply != null) {
         this.applyPower(this.supply);
         EmergencyConfig.Device device = this.device();
         double measured = this.supply.getNetwork() != null ? Math.abs(this.supply.potentialDifference()) : 0.0;
         if (!Double.isFinite(measured)) {
            measured = 0.0;
         }

         this.voltage = measured;
         double threshold = EmergencyConfig.minInputVoltage() * (this.mains ? 0.95 : 1.0);
         if (measured >= threshold) {
            if (!this.mains) {
               this.forceSync = true;
            }

            this.mains = true;
            this.mainsLostTicks = 0;
         } else if (this.mains && ++this.mainsLostTicks >= 5) {
            this.mains = false;
            this.mainsLostTicks = 0;
            this.forceSync = true;
         }

         if (this.mains && !this.commissioned) {
            this.commissioned = true;
            this.setUnsaved();
         }

         int emergencyTicks = EmergencyConfig.emergencyTicks(device);
         double previousCharge = this.charge;
         if (this.mains) {
            this.charging = this.charge < 1.0;
            if (this.charging) {
               this.charge = Math.min(1.0, this.charge + 1.0 / (double)EmergencyConfig.rechargeTicks(device));
            }
         } else {
            this.charging = false;
            if (this.commissioned && this.charge > 0.0) {
               this.charge = Math.max(0.0, this.charge - 1.0 / (double)emergencyTicks);
            }
         }

         if (this.charge != previousCharge) {
            this.setUnsaved();
         }

         double resistance = regulatedResistance(device, measured, this.charging, this.lampLitOnMains());
         double oldResistance = this.supply.getResistance();
         if (Math.abs(resistance - oldResistance) > oldResistance * 0.02) {
            this.supply.setResistance(resistance);
         }

         this.updateStatus(previousCharge, emergencyTicks);
         this.syncToClients();
      }
   }

   private void updateStatus(double previousCharge, int emergencyTicks) {
      BlockState state = this.getBlockState();
      if (state.hasProperty(EmergencyProperties.STATUS)) {
         EmergencyStatus target;
         if (this.mains) {
            target = EmergencyStatus.MAINS;
            this.flickerDark = false;
         } else if (this.commissioned && !(this.charge <= 0.0)) {
            target = this.charge < EmergencyConfig.lowBatteryFraction() ? EmergencyStatus.LOW : EmergencyStatus.BATTERY;
            int flickerTicks = EmergencyConfig.flickerTicks();
            double remainingTicks = this.charge * (double)emergencyTicks;
            if (flickerTicks > 0 && remainingTicks <= (double)flickerTicks) {
               float dying = 1.0F - (float)(remainingTicks / (double)flickerTicks);
               if (--this.flickerTimer <= 0) {
                  this.flickerDark = !this.flickerDark;
                  this.flickerTimer = this.flickerDark
                     ? 1 + this.level.random.nextInt(2 + (int)(dying * 6.0F))
                     : 1 + this.level.random.nextInt(Math.max(1, 10 - (int)(dying * 8.0F)));
               }

               if (this.flickerDark) {
                  target = EmergencyStatus.OFF;
               }
            } else {
               this.flickerDark = false;
            }
         } else {
            target = EmergencyStatus.OFF;
            this.flickerDark = false;
         }

         if (previousCharge > 0.0 && this.charge <= 0.0 && !this.mains) {
            this.playDeathEffects();
         }

         if (state.getValue(EmergencyProperties.STATUS) != target) {
            this.level.setBlock(this.worldPosition, (BlockState)state.setValue(EmergencyProperties.STATUS, target), 2);
         }

         int comparator = this.comparatorLevel();
         if (comparator != this.lastComparatorLevel) {
            this.lastComparatorLevel = comparator;
            this.level.updateNeighbourForOutputSignal(this.worldPosition, state.getBlock());
         }
      }
   }

   private void playDeathEffects() {
      this.level.playSound(null, this.worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.8F);
      if (this.level instanceof ServerLevel serverLevel) {
         Vec3 center = Vec3.atCenterOf(this.worldPosition);
         serverLevel.sendParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, 4, 0.25, 0.1, 0.25, 0.01);
      }
   }

   private void syncToClients() {
      if (this.syncCooldown > 0 && !this.forceSync) {
         this.syncCooldown--;
      } else {
         if (this.forceSync
            || Math.abs(this.charge - this.syncedCharge) >= 0.005
            || Math.abs(this.voltage - this.syncedVoltage) >= 0.5
            || this.charging != this.syncedCharging) {
            this.forceSync = false;
            this.syncedCharge = this.charge;
            this.syncedVoltage = this.voltage;
            this.syncedCharging = this.charging;
            this.syncCooldown = 10;
            this.sendData();
         }
      }
   }

   public double getCharge() {
      return this.charge;
   }

   public void setCharge(double charge) {
      this.charge = Mth.clamp(charge, 0.0, 1.0);
      this.forceSync = true;
      this.setChanged();
   }

   public boolean isOnMains() {
      return this.mains;
   }

   public int comparatorLevel() {
      return this.charge <= 0.0 ? 0 : Mth.clamp((int)Math.ceil(this.charge * 15.0), 1, 15);
   }

   private int remainingSeconds() {
      return (int)Math.ceil(this.charge * (double)EmergencyConfig.emergencyTicks(this.device()) / 20.0);
   }

   private EmergencyStatus displayedStatus() {
      BlockState state = this.getBlockState();
      if (this.mains) {
         return EmergencyStatus.MAINS;
      } else if (this.commissioned && !(this.charge <= 0.0)) {
         return state.hasProperty(EmergencyProperties.STATUS) && state.getValue(EmergencyProperties.STATUS) == EmergencyStatus.LOW
            ? EmergencyStatus.LOW
            : EmergencyStatus.BATTERY;
      } else {
         return EmergencyStatus.OFF;
      }
   }

   private MutableComponent statusText() {
      EmergencyStatus status = this.displayedStatus();

      String key = switch (status) {
         case MAINS -> this.charging ? "status.mains_charging" : (this.lampLitOnMains() ? "status.mains" : "status.standby");
         case BATTERY -> this.batteryStatusKey();
         case LOW -> "status.low";
         case OFF -> this.commissioned ? "status.off" : "status.waiting";
      };

      ChatFormatting colour = switch (status) {
         case MAINS -> ChatFormatting.GREEN;
         case BATTERY -> ChatFormatting.GOLD;
         case LOW -> ChatFormatting.RED;
         case OFF -> ChatFormatting.DARK_GRAY;
      };
      return Component.translatable(LANG + "." + key).withStyle(colour);
   }

   private ChatFormatting chargeColour() {
      if (this.charge >= 0.5) {
         return ChatFormatting.GREEN;
      } else {
         return this.charge >= EmergencyConfig.lowBatteryFraction() ? ChatFormatting.YELLOW : ChatFormatting.RED;
      }
   }

   public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
      lang().translate(this.goggleHeaderKey(), new Object[0]).forGoggles(tooltip);
      this.addGoggleDetails(tooltip);
      lang().translate("goggles.status", new Object[0]).style(ChatFormatting.GRAY).forGoggles(tooltip);
      lang().add(this.statusText()).forGoggles(tooltip, 1);
      lang().translate("goggles.battery", new Object[0]).style(ChatFormatting.GRAY).forGoggles(tooltip);
      lang()
         .text(Format.percent(this.charge))
         .style(this.chargeColour())
         .add(Component.literal("  " + this.chargeBar()).withStyle(ChatFormatting.DARK_GRAY))
         .forGoggles(tooltip, 1);
      lang().translate("goggles.backup_time", new Object[0]).style(ChatFormatting.GRAY).forGoggles(tooltip);
      lang().text(Format.duration(this.remainingSeconds())).style(ChatFormatting.AQUA).forGoggles(tooltip, 1);
      lang().translate("goggles.input", new Object[0]).style(ChatFormatting.GRAY).forGoggles(tooltip);
      lang().text(String.format(Locale.ROOT, "%.1f V", this.voltage)).style(ChatFormatting.DARK_AQUA).forGoggles(tooltip, 1);
      return true;
   }

   private String chargeBar() {
      int filled = Mth.clamp((int)Math.round(this.charge * 10.0), 0, 10);
      return "|".repeat(filled) + ".".repeat(10 - filled);
   }

   protected static LangBuilder lang() {
      return new LangBuilder(LANG);
   }

   protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
      super.write(tag, registries, clientPacket);
      tag.putDouble("Charge", this.charge);
      tag.putBoolean("Mains", this.mains);
      tag.putBoolean("Commissioned", this.commissioned);
      if (clientPacket) {
         tag.putFloat("Voltage", (float)this.voltage);
         tag.putBoolean("Charging", this.charging);
      }
   }

   protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
      super.read(tag, registries, clientPacket);
      if (tag.contains("Charge")) {
         this.charge = Mth.clamp(tag.getDouble("Charge"), 0.0, 1.0);
      }

      this.mains = tag.getBoolean("Mains");
      this.commissioned = tag.getBoolean("Commissioned");
      if (clientPacket) {
         this.voltage = (double)tag.getFloat("Voltage");
         this.charging = tag.getBoolean("Charging");
      }
   }

   protected void applyImplicitComponents(DataComponentInput input) {
      super.applyImplicitComponents(input);
      Float stored = (Float)input.get((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get());
      this.charge = stored == null ? 1.0 : (double)Mth.clamp(stored, 0.0F, 1.0F);
   }

   protected void collectImplicitComponents(Builder builder) {
      super.collectImplicitComponents(builder);
      builder.set((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get(), (float)this.charge);
   }
}
