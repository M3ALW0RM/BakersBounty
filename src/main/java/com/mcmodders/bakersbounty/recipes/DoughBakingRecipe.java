package com.mcmodders.bakersbounty.recipes;

import com.mcmodders.bakersbounty.dough.Rustic;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/** A campfire recipe where rustic dough bakes into rustic bread. A plain one would lose that. */
public class DoughBakingRecipe extends CampfireCookingRecipe {

    public DoughBakingRecipe(String group, CookingBookCategory category, Ingredient ingredient, ItemStack result,
                             float experience, int cookingTime) {
        super(group, category, ingredient, result, experience, cookingTime);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        ItemStack bread = super.assemble(input, registries);
        return Rustic.is(input.item()) ? Rustic.make(bread) : bread;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.DOUGH_BAKING_SERIALIZER.get();
    }
}
