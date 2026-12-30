package dev.mod_fittedfacades;

import appeng.core.definitions.AEItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Shapeless conversion that carries the source facade's material into the result. */
final class FitRecipe extends CustomRecipe {
    FitRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static ItemStack result(CraftingInput input) {
        if (input.ingredientCount() != 2) return ItemStack.EMPTY;
        ItemStack facade = ItemStack.EMPTY;
        Finish finish = null;
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(AEItems.FACADE.get())) facade = stack;
            else finish = Nuggets.identify(stack);
        }
        if (finish == null || facade.isEmpty()) return ItemStack.EMPTY;
        return AEItems.FACADE.get().getTextureItem(facade).getItem() instanceof BlockItem
                ? finish.apply(facade.transmuteCopy(FittedFacades.ITEM, 1)) : ItemStack.EMPTY;
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        return !result(input).isEmpty();
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return result(input);
    }

    @Override public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override public RecipeSerializer<?> getSerializer() {
        return FittedFacades.RECIPE.get();
    }
}
