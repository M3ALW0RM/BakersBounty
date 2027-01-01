package com.mcmodders.kithplants;

import com.mcmodders.foodways.Roastable;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * Roasts a {@link Roastable} on a campfire, so that our food needs no other mod. It keeps everything it would in an oven.
 */
public class RoastingRecipe extends CampfireCookingRecipe {

    public RoastingRecipe(String group, CookingBookCategory category, Ingredient ingredient, ItemStack result, float experience, int cookingTime) {
        super(group, category, ingredient, result, experience, cookingTime);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        ItemStack roasted = Roastable.roast(input.item());
        return roasted.isEmpty() ? super.assemble(input, registries) : roasted.copyWithCount(1);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return KithPlants.ROASTING.get();
    }
}
