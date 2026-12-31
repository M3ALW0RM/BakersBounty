package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/** A campfire recipe where the nut stays the variety it was. */
public class ChestnutRoastingRecipe extends CampfireCookingRecipe {

    public ChestnutRoastingRecipe(String group, CookingBookCategory category, Ingredient ingredient, ItemStack result, float experience, int cookingTime) {
        super(group, category, ingredient, result, experience, cookingTime);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        ItemStack roasted = super.assemble(input, registries);
        Strain strain = Strain.of(input.item());
        return strain == null ? roasted : TreeItem.of(roasted.getItem(), strain, roasted.getCount());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return KithPlants.CHESTNUT_ROASTING.get();
    }
}
