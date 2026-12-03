package au.pgsparky.emergency.recipe;

import au.pgsparky.emergency.compat.PortableBatteries;
import au.pgsparky.emergency.registry.EmergencyComponents;
import au.pgsparky.emergency.registry.EmergencyRecipes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

public class BatteryShapedRecipe extends ShapedRecipe {
   public BatteryShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result, boolean showNotification) {
      super(group, category, pattern, result, showNotification);
   }

   private static BatteryShapedRecipe fromShaped(ShapedRecipe recipe) {
      ShapedRecipePattern pattern = (ShapedRecipePattern)ObfuscationReflectionHelper.getPrivateValue(ShapedRecipe.class, recipe, "pattern");
      return new BatteryShapedRecipe(recipe.getGroup(), recipe.category(), pattern, recipe.getResultItem(null), recipe.showNotification());
   }

   public ItemStack assemble(CraftingInput input, Provider registries) {
      ItemStack crafted = super.assemble(input, registries);

      for (int i = 0; i < input.size(); i++) {
         ItemStack ingredient = input.getItem(i);
         if (PortableBatteries.isPortableBattery(ingredient)) {
            crafted.set((DataComponentType)EmergencyComponents.BATTERY_CHARGE.get(), PortableBatteries.chargeFraction(ingredient));
            break;
         }
      }

      return crafted;
   }

   public RecipeSerializer<?> getSerializer() {
      return (RecipeSerializer<?>)EmergencyRecipes.BATTERY_SHAPED.get();
   }

   public static class Serializer implements RecipeSerializer<BatteryShapedRecipe> {
      private static final MapCodec<BatteryShapedRecipe> CODEC = RecipeSerializer.SHAPED_RECIPE.codec().xmap(BatteryShapedRecipe::fromShaped, recipe -> recipe);
      private static final StreamCodec<RegistryFriendlyByteBuf, BatteryShapedRecipe> STREAM_CODEC = RecipeSerializer.SHAPED_RECIPE
         .streamCodec()
         .map(BatteryShapedRecipe::fromShaped, recipe -> recipe);

      public MapCodec<BatteryShapedRecipe> codec() {
         return CODEC;
      }

      public StreamCodec<RegistryFriendlyByteBuf, BatteryShapedRecipe> streamCodec() {
         return STREAM_CODEC;
      }
   }
}
