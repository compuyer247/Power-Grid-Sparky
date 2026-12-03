package au.pgsparky.tube;

import au.pgsparky.PGSparky;
import au.pgsparky.item.FluorescentTubeItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public final class TubeColors {
    private TubeColors() {}

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PGSparky.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, PGSparky.MOD_ID);

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeColor>> COLOR =
            COMPONENTS.registerComponentType("tube_color",
                    builder -> builder.persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<DyeRecipe>> DYE_RECIPE =
            RECIPES.register("tube_dyeing", () -> new SimpleCraftingRecipeSerializer<>(DyeRecipe::new));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        RECIPES.register(modBus);
    }

    @Nullable
    public static DyeColor of(DyeColor dye) {
        return dye == DyeColor.WHITE ? null : dye;
    }

    @Nullable
    public static DyeColor get(ItemStack stack) {
        return stack.get(COLOR);
    }

    public static void set(ItemStack stack, @Nullable DyeColor color) {
        if (color == null)
            stack.remove(COLOR);
        else
            stack.set(COLOR, color);
    }

    private static final int BLACK_LIGHT = 0x5A1EFF;

    public static int light(@Nullable DyeColor color) {
        if (color == null)
            return 0xFFFFFF;
        if (color == DyeColor.BLACK)
            return BLACK_LIGHT;
        int rgb = color.getTextureDiffuseColor() & 0xFFFFFF;
        if (color == DyeColor.GRAY || color == DyeColor.LIGHT_GRAY)
            return mix(rgb, 0xFFFFFF, 0.4f);

        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        float k = 255f / Math.max(1, Math.max(r, Math.max(g, b)));
        return (int) (r * k) << 16 | (int) (g * k) << 8 | (int) (b * k);
    }

    public static float halo(@Nullable DyeColor color) {
        return color == null ? 1f : 0.5f;
    }

    public static int glass(@Nullable DyeColor color, boolean lit) {
        if (color == null)
            return 0xFFFFFF;
        if (lit)
            return mix(light(color), 0xFFFFFF, color == DyeColor.BLACK ? 0.12f : 0.22f);
        if (color == DyeColor.BLACK)
            return 0x2B2240;
        return mix(color.getTextureDiffuseColor() & 0xFFFFFF, 0xFFFFFF, 0.15f);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    public static class DyeRecipe extends CustomRecipe {
        public DyeRecipe(CraftingBookCategory category) {
            super(category);
        }

        private static ItemStack result(CraftingInput input) {
            ItemStack tube = ItemStack.EMPTY;
            DyeColor dye = null;
            int tubes = 0;
            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);
                if (stack.isEmpty())
                    continue;
                if (stack.getItem() instanceof FluorescentTubeItem && (tubes == 0 || ItemStack.isSameItemSameComponents(tube, stack))) {
                    tube = stack;
                    tubes++;
                } else if (stack.getItem() instanceof DyeItem item && dye == null) {
                    dye = item.getDyeColor();
                } else {
                    return ItemStack.EMPTY;
                }
            }
            if (tubes == 0 || dye == null || of(dye) == get(tube))
                return ItemStack.EMPTY;
            ItemStack out = tube.copyWithCount(tubes);
            set(out, of(dye));
            return out;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return !result(input).isEmpty();
        }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            return result(input);
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            return width * height >= 2;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return DYE_RECIPE.get();
        }
    }
}
