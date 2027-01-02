package com.mcmodders.bakersbounty.datagen;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.dough.Grind;
import com.mcmodders.bakersbounty.dough.Scoring;
import com.mcmodders.bakersbounty.recipes.BonusShapelessRecipe;
import com.mcmodders.bakersbounty.recipes.DoughBakingRecipe;
import com.mcmodders.bakersbounty.recipes.OvenBakingRecipe;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.bakersbounty.registry.ModRecipes;
import com.mcmodders.bakersbounty.world.level.block.EinkornBlock;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.conditions.TagEmptyCondition;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {

    /** From any mod that has them, such as Plant Plenitude. */
    private static final TagKey<Item> CHESTNUTS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "nuts/chestnut"));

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


        grinding(output, Grain.WHEAT, Items.WHEAT_SEEDS);
        grinding(output, Grain.EINKORN, ModItems.EINKORN_SEEDS);
        // We have no chestnuts ourselves
        QuernRecipeBuilder.grinding(RecipeCategory.FOOD, Grain.CHESTNUT.getFlour())
                .requires(Ingredient.of(CHESTNUTS))
                .unlockedBy("has_chestnut", has(CHESTNUTS))
                .save(output.withConditions(new NotCondition(new TagEmptyCondition(CHESTNUTS))), "chestnuts_to_flour");
        sacs(output, Grain.CHESTNUT);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.WHEAT_SEEDS)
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

        campfireBaking(output, ModItems.SMALL_COARSE_FLAT_DOUGH, ModItems.SMALL_COARSE_FLATBREAD, 0.35F, 600);
        campfireBaking(output, ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_FLATBREAD, 1.4F, 1200);
        campfireBaking(output, ModItems.COARSE_TWIST_DOUGH, ModItems.COARSE_TWIST, 0.35F, 600);
        ovenBaking(output, ModItems.SMALL_COARSE_FLAT_DOUGH, ModItems.SMALL_COARSE_FLATBREAD, 240);
        ovenBaking(output, ModItems.COARSE_FLAT_DOUGH, ModItems.COARSE_FLATBREAD, 400);
        ovenBaking(output, ModItems.COARSE_LOAF_DOUGH, ModItems.COARSE_LOAF, 500);
        ovenBaking(output, ModItems.COARSE_LONG_LOAF_DOUGH, ModItems.COARSE_LONG_LOAF, 500);
        ovenBaking(output, ModItems.COARSE_BUN_DOUGH, ModItems.COARSE_BUN, 300);

        campfireBaking(output, ModItems.SMALL_GRITTY_FLAT_DOUGH, ModItems.SMALL_GRITTY_FLATBREAD, 0.35F, 600);
        campfireBaking(output, ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLATBREAD, 1.4F, 1200);
        campfireBaking(output, ModItems.GRITTY_TWIST_DOUGH, ModItems.GRITTY_TWIST, 0.35F, 600);
        ovenBaking(output, ModItems.SMALL_GRITTY_FLAT_DOUGH, ModItems.SMALL_GRITTY_FLATBREAD, 240);
        ovenBaking(output, ModItems.GRITTY_FLAT_DOUGH, ModItems.GRITTY_FLATBREAD, 400);
        ovenBaking(output, ModItems.GRITTY_LOAF_DOUGH, ModItems.GRITTY_LOAF, 500);
        ovenBaking(output, ModItems.GRITTY_LONG_LOAF_DOUGH, ModItems.GRITTY_LONG_LOAF, 500);
        ovenBaking(output, ModItems.GRITTY_BUN_DOUGH, ModItems.GRITTY_BUN, 300);

        scoringPattern(output, Scoring.CROSS, Items.STICK);
        scoringPattern(output, Scoring.SLASHES, Items.FLINT);
        scoringPattern(output, Scoring.LATTICE, Items.STRING);
        scoringPattern(output, Scoring.SPIRAL, Items.FERN);
        scoringPattern(output, Scoring.WHEAT_EAR, Items.WHEAT);
        scoringPattern(output, Scoring.SUN, Items.SUNFLOWER);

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

    /** Paper, and something that has the pattern in it. */
    private static void scoringPattern(RecipeOutput output, Scoring scoring, ItemLike model) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, scoring.getPattern())
                .requires(Items.PAPER)
                .requires(model)
                .unlockedBy("has_sickle", has(ModItems.SICKLE))
                .unlockedBy("has_loaf_dough", has(ModItems.COARSE_LOAF_DOUGH))
                .unlockedBy("has_gritty_loaf_dough", has(ModItems.GRITTY_LOAF_DOUGH))
                .save(output);
    }

    /** One seed makes one flour: gritty by hand with a ground stone, which is kept, and coarse in a quern. Sacs hold nine. */
    private static void grinding(RecipeOutput output, Grain grain, ItemLike seeds) {
        String name = BakersBounty.MODID + ":" + grain.key() + "_flour";
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, grain.getFlour(Grind.GRITTY, 1))
                .requires(ModItems.GROUND_STONE)
                .requires(seeds)
                .unlockedBy("has_seeds", has(seeds))
                .unlockedBy("has_ground_stone", has(ModItems.GROUND_STONE))
                .save(output, name + "_grinding");

        QuernRecipeBuilder.grinding(RecipeCategory.FOOD, grain.getFlour())
                .requires(seeds)
                .unlockedBy("has_seeds", has(seeds))
                .unlockedBy("has_quern", has(ModBlocks.QUERN.get()))
                .save(output, grain.key() + "_seeds_to_flour");

        sacs(output, grain);
    }

    private static void sacs(RecipeOutput output, Grain grain) {
        String name = BakersBounty.MODID + ":" + grain.key() + "_flour";
        for (Grind grind : grain.getGrinds()) {
            ItemStack flour = grain.getFlour(grind, 1);
            ItemStack sac = grain.getSac(grind);
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, sac)
                    .requires(DataComponentIngredient.of(false, ModDataComponents.GRIND, grind, flour.getItem()), 9)
                    .unlockedBy("has_flour", has(flour.getItem()))
                    .save(output, name + "_sac_" + grind.key());
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, flour.copyWithCount(9))
                    .requires(DataComponentIngredient.of(false, ModDataComponents.GRIND, grind, sac.getItem()))
                    .unlockedBy("has_flour_sac", has(sac.getItem()))
                    .save(output, name + "_" + grind.key() + "_from_sac");
        }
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
