package au.pgsparky.emergency.registry;

import au.pgsparky.PGSparky;

import au.pgsparky.emergency.recipe.BatteryShapedRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EmergencyRecipes {
   public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, PGSparky.MOD_ID);
   public static final DeferredHolder<RecipeSerializer<?>, BatteryShapedRecipe.Serializer> BATTERY_SHAPED = SERIALIZERS.register(
      "crafting_shaped_battery", BatteryShapedRecipe.Serializer::new
   );

   private EmergencyRecipes() {
   }
}
