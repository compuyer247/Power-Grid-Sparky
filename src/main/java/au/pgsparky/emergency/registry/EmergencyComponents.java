package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.DataComponents;

public final class EmergencyComponents {
   public static final DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PGSparky.MOD_ID);
   public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> BATTERY_CHARGE = COMPONENTS.registerComponentType(
      "battery_charge", builder -> builder.persistent(Codec.floatRange(0.0F, 1.0F)).networkSynchronized(ByteBufCodecs.FLOAT)
   );

   private EmergencyComponents() {
   }
}
