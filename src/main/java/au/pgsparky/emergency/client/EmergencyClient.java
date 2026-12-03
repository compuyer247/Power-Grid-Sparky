package au.pgsparky.emergency.client;

import au.pgsparky.emergency.registry.EmergencyItems;
import com.simibubi.create.foundation.item.TooltipModifier;
import com.simibubi.create.foundation.item.ItemDescription.Modifier;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.patryk3211.powergrid.electricity.info.ElectricPropertiesUtils;
import org.patryk3211.powergrid.electricity.info.IHaveElectricProperties;

public final class EmergencyClient {
   private EmergencyClient() {
   }

   public static void init(IEventBus modBus) {
      modBus.addListener(EmergencyClient::onClientSetup);
   }

   private static void onClientSetup(FMLClientSetupEvent event) {
      event.enqueueWork(() -> {
         registerTooltip((Item)EmergencyItems.EXIT_SIGN.get());
         registerTooltip((Item)EmergencyItems.EMERGENCY_LIGHT.get());
      });
   }

   private static void registerTooltip(Item item) {
      TooltipModifier modifier = new Modifier(item, Palette.STANDARD_CREATE);
      if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof IHaveElectricProperties properties) {
         modifier = modifier.andThen(
            event -> ElectricPropertiesUtils.modify(properties, event.getItemStack(), event.getEntity(), event.getFlags(), event.getToolTip())
         );
      }

      TooltipModifier.REGISTRY.register(item, modifier);
   }
}
