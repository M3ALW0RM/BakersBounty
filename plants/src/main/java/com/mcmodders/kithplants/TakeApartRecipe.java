package com.mcmodders.kithplants;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.chili.ChiliItem;
import com.mcmodders.kithplants.tree.TreeItem;
import com.mcmodders.kithplants.tree.TreeKind;
import com.mcmodders.kithplants.tree.TreeLooks;
import com.mojang.serialization.MapCodec;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

/** A shapeless recipe that takes a harvest apart into seeds, cloves or halves, which are of the strain that the harvest grew on. */
public class TakeApartRecipe extends ShapelessRecipe {

    public TakeApartRecipe(ShapelessRecipe base) {
        super(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
    }

    /** Pass this to a shapeless recipe builder's save. */
    public static RecipeOutput wrap(RecipeOutput output) {
        return new RecipeOutput() {
            @Override
            public Advancement.Builder advancement() {
                return output.advancement();
            }

            @Override
            public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
                output.accept(id, new TakeApartRecipe((ShapelessRecipe) recipe), advancement, conditions);
            }
        };
    }

    /** Green chilies have no seeds yet. */
    @Override
    public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level) && input.items().stream().noneMatch(ChiliItem::isGreen);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack parts = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            Strain strain = Strain.of(stack);
            if (strain != null) {
                parts.set(Foodways.STRAIN, strain);
            }
            // A bulb knows how many are in it
            parts.setCount(stack.getOrDefault(KithPlants.CLOVES, parts.getCount()));
        }
        // What follows from the strain, such as the weight of a clove
        parts.getItem().verifyComponentsAfterLoad(parts);
        return parts;
    }

    /** A plum leaves its pit in the grid. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(KithPlants.PLUM)) {
                remaining.set(slot, TreeItem.of(KithPlants.PLUM_PIT.get(), TreeLooks.of(stack, TreeKind.PLUM), 1));
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return KithPlants.TAKE_APART.get();
    }

    public static class Serializer implements RecipeSerializer<TakeApartRecipe> {

        private static final MapCodec<TakeApartRecipe> CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(TakeApartRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, TakeApartRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(TakeApartRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<TakeApartRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TakeApartRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
