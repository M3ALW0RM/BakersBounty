package com.mcmodders.bakersbounty.datagen;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.recipes.BonusShapelessRecipe;
import com.mcmodders.bakersbounty.recipes.DoughBakingRecipe;
import com.mcmodders.bakersbounty.recipes.OvenBakingRecipe;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mcmodders.bakersbounty.world.level.block.EinkornBlock;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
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

        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModBlocks.STONE_OVEN.get())
                .pattern("SSS")
                .pattern("SCS")
                .pattern("BBB")
                .define('S', Items.STONE_BRICKS)
                .define('C', Items.CAMPFIRE)
                .define('B', Items.BRICK)
                .unlockedBy("has_brick", has(Items.BRICK))
                .unlockedBy("has_dough", has(ModItems.GRITTY_LOAF_DOUGH))
                .unlockedBy("has_coarse_dough", has(ModItems.COARSE_LOAF_DOUGH))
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

        campfireBaking(output, ModItems.SMALL_COARSE_FLAT_DOUGH, ModItems.SMALL_COARSE_FLATBREAD, 0.35F, 600);
        campfireBaking(output, ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_FLATBREAD, 1.4F, 1200);
        campfireBaking(output, ModItems.COARSE_TWIST_DOUGH, ModItems.COARSE_TWIST, 0.35F, 600);
        ovenBaking(output, ModItems.SMALL_COARSE_FLAT_DOUGH, ModItems.SMALL_COARSE_FLATBREAD, 240);
        ovenBaking(output, ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_FLATBREAD, 400);
        ovenBaking(output, ModItems.COARSE_LOAF_DOUGH, ModItems.COARSE_LOAF, 500);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GRITTY_FLOUR_SAC.get(), 1)
                .requires(ModItems.GRITTY_WHEAT_FLOUR, 9)
                .unlockedBy("has_wheat_flour", has(ModItems.GRITTY_WHEAT_FLOUR))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.GRITTY_WHEAT_FLOUR.get(), 9)
                .requires(ModItems.GRITTY_FLOUR_SAC)
                .unlockedBy("has_flour_sac", has(ModItems.GRITTY_FLOUR_SAC))
                .save(output, BakersBounty.MODID + ":gritty_wheat_flour_from_sac");

        campfireBaking(output, ModItems.SMALL_GRITTY_FLAT_DOUGH, ModItems.SMALL_GRITTY_FLATBREAD, 0.35F, 600);
        campfireBaking(output, ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLATBREAD, 1.4F, 1200);
        campfireBaking(output, ModItems.GRITTY_TWIST_DOUGH, ModItems.GRITTY_TWIST, 0.35F, 600);
        ovenBaking(output, ModItems.SMALL_GRITTY_FLAT_DOUGH, ModItems.SMALL_GRITTY_FLATBREAD, 240);
        ovenBaking(output, ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLATBREAD, 400);
        ovenBaking(output, ModItems.GRITTY_LOAF_DOUGH, ModItems.GRITTY_LOAF, 500);

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SICKLE.get())
                .pattern(" I")
                .pattern("I ")
                .pattern(" S")
                .define('I', Items.IRON_INGOT)
                .define('S', Items.STICK)
                .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                .save(output);

        // Bread is baked, so Minecraft's own recipe is switched off, along with what unlocks it
        ShapedRecipeBuilder.shaped(RecipeCategory.FOOD, Items.BREAD)
                .pattern("###")
                .define('#', Items.WHEAT)
                .unlockedBy("has_wheat", has(Items.WHEAT))
                .save(output.withConditions(net.neoforged.neoforge.common.conditions.FalseCondition.INSTANCE), ResourceLocation.withDefaultNamespace("bread"));

        // Sheaves out-yield breaking the crop by hand, which is the reward for cutting and drying
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.WHEAT_SEEDS, 6)
                .requires(ModItems.DRIED_WHEAT_SHEAF)
                .unlockedBy("has_dried_wheat_sheaf", has(ModItems.DRIED_WHEAT_SHEAF))
                .save(output, BakersBounty.MODID + ":dried_wheat_sheaf_to_seeds");

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.EINKORN_SEEDS.get(), 4)
                .requires(ModItems.DRIED_EINKORN_SHEAF)
                .unlockedBy("has_dried_einkorn_sheaf", has(ModItems.DRIED_EINKORN_SHEAF))
                .save(BonusShapelessRecipe.addTo(output, new ItemStack(Items.WHEAT_SEEDS), EinkornBlock.WHEAT_SEED_CHANCE),
                        BakersBounty.MODID + ":dried_einkorn_sheaf_to_seeds");

    }

    /** Dough itself has no recipe: it is made by hand on a block, and only shaped dough bakes. */
    private static void campfireBaking(RecipeOutput output, ItemLike dough, ItemLike bread, float experience, int ticks) {
        SimpleCookingRecipeBuilder.generic(Ingredient.of(dough), RecipeCategory.FOOD, new ItemStack(bread), experience, ticks,
                        ModRecipes.DOUGH_BAKING_SERIALIZER.get(), DoughBakingRecipe::new)
                .unlockedBy("has_dough", has(dough))
                .save(output);
    }

    /** @param ticks until it is golden, by a hot fire */
    private static void ovenBaking(RecipeOutput output, ItemLike dough, ItemLike bread, int ticks) {
        SimpleCookingRecipeBuilder.generic(Ingredient.of(dough), RecipeCategory.FOOD, new ItemStack(bread), 0, ticks,
                        ModRecipes.OVEN_BAKING_SERIALIZER.get(), OvenBakingRecipe::new)
                .unlockedBy("has_dough", has(dough))
                .save(output, ResourceLocation.fromNamespaceAndPath(BakersBounty.MODID, "oven/" + RecipeBuilder.getDefaultRecipeId(bread).getPath()));
    }
}
