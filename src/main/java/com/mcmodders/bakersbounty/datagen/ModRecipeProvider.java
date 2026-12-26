package com.mcmodders.bakersbounty.datagen;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;

import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.GROUND_STONE.get())
                .pattern("SS")
                .define('S', Items.STONE)
                .unlockedBy("has_stone", has(Items.STONE))
                .save(output);


        // Hand grinding: ground stone (kept) + 1 wheat or einkorn seed = 1 gritty flour
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GRITTY_WHEAT_FLOUR.get())
                .requires(ModItems.GROUND_STONE)
                .requires(Ingredient.of(Items.WHEAT_SEEDS, ModItems.EINKORN_SEEDS))
                .unlockedBy("has_wheat_seeds", has(Items.WHEAT_SEEDS))
                .unlockedBy("has_einkorn_seeds", has(ModItems.EINKORN_SEEDS))
                .unlockedBy("has_ground_stone", has(ModItems.GROUND_STONE))
                .save(output, BakersBounty.MODID + ":wheat_flour_grinding");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.WHEAT_SEEDS, 3)
                .requires(Tags.Items.CROPS_WHEAT)
                .unlockedBy("has_wheat", has(Tags.Items.CROPS_WHEAT))
                .save(output, BakersBounty.MODID + ":wheat_threshing");

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.QUERN.get())
                .pattern(" S#")
                .pattern(" S ")
                .pattern("WWW")
                .define('S', Items.SMOOTH_STONE_SLAB)
                .define('W', ItemTags.WOODEN_SLABS)
                .define('#', Items.STICK)
                .unlockedBy("has_stone_slab", has(Items.STONE_SLAB))
                .unlockedBy("has_stone_slab", has(ItemTags.WOODEN_SLABS))
                .save(output);

        QuernRecipeBuilder.grinding(RecipeCategory.FOOD, ModItems.COARSE_WHEAT_FLOUR.get())
                .requires(Ingredient.of(Items.WHEAT_SEEDS, ModItems.EINKORN_SEEDS))
                .unlockedBy("has_wheat_seeds", has(Items.WHEAT_SEEDS))
                .unlockedBy("has_einkorn_seeds", has(ModItems.EINKORN_SEEDS))
                .unlockedBy("has_quern", has(ModBlocks.QUERN.get()))
                .save(output, "wheat_seeds_to_flour");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.COARSE_FLOUR_SAC.get(), 1)
                .requires(ModItems.COARSE_WHEAT_FLOUR, 9)
                .unlockedBy("has_wheat_flour", has(ModItems.COARSE_WHEAT_FLOUR))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.COARSE_WHEAT_FLOUR.get(), 9)
                .requires(ModItems.COARSE_FLOUR_SAC)
                .unlockedBy("has_flour_sac", has(ModItems.COARSE_FLOUR_SAC))
                .save(output, BakersBounty.MODID + ":coarse_wheat_flour_from_sac");

        flatbread(output, ModItems.COARSE_WHEAT_FLOUR, ModItems.COARSE_DOUGH_BALL, ModItems.SMALL_COARSE_FLATBREAD,
                ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_FLATBREAD);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GRITTY_FLOUR_SAC.get(), 1)
                .requires(ModItems.GRITTY_WHEAT_FLOUR, 9)
                .unlockedBy("has_wheat_flour", has(ModItems.GRITTY_WHEAT_FLOUR))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GRITTY_WHEAT_FLOUR.get(), 9)
                .requires(ModItems.GRITTY_FLOUR_SAC)
                .unlockedBy("has_flour_sac", has(ModItems.GRITTY_FLOUR_SAC))
                .save(output, BakersBounty.MODID + ":gritty_wheat_flour_from_sac");

        flatbread(output, ModItems.GRITTY_WHEAT_FLOUR, ModItems.GRITTY_DOUGH_BALL, ModItems.SMALL_GRITTY_FLATBREAD,
                ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLATBREAD);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SICKLE.get())
                .pattern(" I")
                .pattern("I ")
                .pattern(" S")
                .define('I', Items.IRON_INGOT)
                .define('S', Items.STICK)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output);

        // Sheaves out-yield breaking the crop by hand, which is the reward for cutting and drying
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.WHEAT_SEEDS, 6)
                .requires(ModItems.DRIED_WHEAT_SHEAF)
                .unlockedBy("has_dried_wheat_sheaf", has(ModItems.DRIED_WHEAT_SHEAF))
                .save(output, BakersBounty.MODID + ":dried_wheat_sheaf_to_seeds");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.EINKORN_SEEDS.get(), 4)
                .requires(ModItems.DRIED_EINKORN_SHEAF)
                .unlockedBy("has_dried_einkorn_sheaf", has(ModItems.DRIED_EINKORN_SHEAF))
                .save(output, BakersBounty.MODID + ":dried_einkorn_sheaf_to_seeds");

    }

    /**
     * 3 flour + water = 1 dough ball, and 4 balls in a square = 1 big dough (which splits back into 4 balls).
     * Balls bake into small flatbreads on a campfire, and big doughs into big ones in twice the time.
     */
    private static void flatbread(RecipeOutput output, ItemLike flour, ItemLike ball, ItemLike smallBread,
                                  ItemLike bigDough, ItemLike bigBread) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, ball)
                .requires(flour, 3)
                .requires(Ingredient.of(ModItems.WATER_BOWL, Items.WATER_BUCKET))
                .unlockedBy("has_flour", has(flour))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.FOOD, bigDough)
                .pattern("##")
                .pattern("##")
                .define('#', ball)
                .unlockedBy("has_dough_ball", has(ball))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, ball, 4)
                .requires(bigDough)
                .unlockedBy("has_big_dough", has(bigDough))
                .save(output, BakersBounty.MODID + ":" + getItemName(ball) + "_from_big_dough");

        campfireBaking(output, ball, smallBread, 0.35F, 600);
        campfireBaking(output, bigDough, bigBread, 1.4F, 1200);
    }

    private static void campfireBaking(RecipeOutput output, ItemLike dough, ItemLike bread, float experience, int ticks) {
        SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(dough), RecipeCategory.FOOD, bread, experience, ticks)
                .unlockedBy("has_dough", has(dough))
                .save(output);
    }
}
