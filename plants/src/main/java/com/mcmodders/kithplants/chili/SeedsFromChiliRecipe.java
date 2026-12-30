package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.MapCodec;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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

/** A shapeless recipe that opens up a chili. The seeds are of the strain that the chili grew on. */
public class SeedsFromChiliRecipe extends ShapelessRecipe {

    public SeedsFromChiliRecipe(ShapelessRecipe base) {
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
                output.accept(id, new SeedsFromChiliRecipe((ShapelessRecipe) recipe), advancement, conditions);
            }
        };
    }

    /** Green ones have no seeds yet. */
    @Override
    public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level) && input.items().stream().noneMatch(ChiliItem::isGreen);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack seeds = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            Strain strain = stack.get(Foodways.STRAIN);
            if (strain != null) {
                Component name = stack.get(DataComponents.CUSTOM_NAME);
                seeds.set(Foodways.STRAIN, name == null ? strain : strain.named(name.getString()));
            }
        }
        return seeds;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return KithPlants.SEEDS_FROM_CHILI.get();
    }

    public static class Serializer implements RecipeSerializer<SeedsFromChiliRecipe> {

        private static final MapCodec<SeedsFromChiliRecipe> CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(SeedsFromChiliRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, SeedsFromChiliRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(SeedsFromChiliRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<SeedsFromChiliRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SeedsFromChiliRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
