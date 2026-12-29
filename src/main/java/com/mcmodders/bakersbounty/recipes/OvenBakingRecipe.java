package com.mcmodders.bakersbounty.recipes;

import com.mcmodders.bakersbounty.dough.DoughTraits;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * What bakes in a stone oven. The time is how long it takes to turn golden by a hot fire. The bread keeps the traits
 * of its dough, and gets the color it has when it is taken out (see Bake).
 */
public class OvenBakingRecipe extends AbstractCookingRecipe {

    public OvenBakingRecipe(String group, CookingBookCategory category, Ingredient ingredient, ItemStack result,
                            float experience, int cookingTime) {
        super(ModRecipes.OVEN_BAKING_TYPE.get(), group, category, ingredient, result, experience, cookingTime);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return DoughTraits.of(input.item()).applyTo(super.assemble(input, registries));
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.OVEN_BAKING_SERIALIZER.get();
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModBlocks.STONE_OVEN);
    }

    /** The recipe book has no tab for ovens. */
    @Override
    public boolean isSpecial() {
        return true;
    }
}
