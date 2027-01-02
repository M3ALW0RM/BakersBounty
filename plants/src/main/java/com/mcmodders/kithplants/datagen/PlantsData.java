package com.mcmodders.kithplants.datagen;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.RoastingRecipe;
import com.mcmodders.kithplants.TakeApartRecipe;
import com.mcmodders.kithplants.bean.BeanLooks;
import com.mcmodders.kithplants.bean.BeanPart;
import com.mcmodders.kithplants.bean.BeanPlantBlock;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliPart;
import com.mcmodders.kithplants.garlic.GarlicBlock;
import com.mcmodders.kithplants.garlic.GarlicLooks;
import com.mcmodders.kithplants.thyme.ThymeBlock;
import com.mcmodders.kithplants.thyme.ThymeLooks;
import com.mcmodders.kithplants.tree.TreeKind;
import com.mcmodders.kithplants.tree.WildTreeFeature;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockColumnConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.DynamicLoot;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

@EventBusSubscriber(modid = KithPlants.MODID)
public class PlantsData {

    /** Where chili grows wild. A list, because the climate can't tell a savanna from a desert. */
    private static final TagKey<Biome> HAS_WILD_CHILI = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_chili"));

    /** Where garlic does: the climate it suits, but not in every such place. */
    private static final TagKey<Biome> HAS_WILD_GARLIC = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_garlic"));

    /** Where thyme does: dry, open hills and plains with a lot of sun. */
    private static final TagKey<Biome> HAS_WILD_THYME = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_thyme"));

    /** Where chestnuts do: broadleaf forests. */
    private static final TagKey<Biome> HAS_WILD_CHESTNUT = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_chestnut"));

    /** Where plums do: open grassland. */
    private static final TagKey<Biome> HAS_WILD_PLUM = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_plum"));

    /** Where beans do, which is the climate they suit. */
    private static final TagKey<Biome> HAS_WILD_BEANS = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_beans"));

    /** Shared with other mods, so that any of them can grind or cook our chestnuts and the other way around. */
    private static final TagKey<Item> CHESTNUTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuts/chestnut"));
    private static final TagKey<Item> NUTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuts"));

    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_CHILI = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_chili"));
    private static final ResourceKey<PlacedFeature> WILD_CHILI_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_chili"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_CHILI = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_chili"));
    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_GARLIC = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_garlic"));
    private static final ResourceKey<PlacedFeature> WILD_GARLIC_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_garlic"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_GARLIC = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_garlic"));
    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_THYME = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_thyme"));
    private static final ResourceKey<PlacedFeature> WILD_THYME_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_thyme"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_THYME = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_thyme"));

    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_CHESTNUT = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_chestnut"));
    private static final ResourceKey<PlacedFeature> WILD_CHESTNUT_TREE = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_chestnut"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_CHESTNUT = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_chestnut"));
    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_PLUM = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_plum"));
    private static final ResourceKey<PlacedFeature> WILD_PLUM_TREE = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_plum"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_PLUM = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_plum"));

    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_BEANS = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_beans"));
    private static final ResourceKey<PlacedFeature> WILD_BEAN_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_beans"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_BEANS = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_beans"));

    /** On average one patch in this many chunks. */
    private static final int CHUNKS_PER_PATCH = 12;
    /** Single trees, and not everywhere that one is tried there is room. Plains are open, so a few plums already look like many. */
    private static final int CHUNKS_PER_CHESTNUT = 10;
    private static final int CHUNKS_PER_PLUM = 40;
    private static final int CHUNKS_PER_BEANS = 6;
    private static final float ROASTING_EXPERIENCE = 0.1F;

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper files = event.getExistingFileHelper();
        boolean server = event.includeServer();

        CompletableFuture<HolderLookup.Provider> registries = generator.addProvider(server, new DatapackBuiltinEntriesProvider(
                output, event.getLookupProvider(), worldgen(), Set.of(KithPlants.MODID))).getRegistryProvider();

        generator.addProvider(server, new BiomeTagsProvider(output, registries, KithPlants.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider lookup) {
                tag(HAS_WILD_CHILI).addTag(BiomeTags.IS_SAVANNA);
                tag(HAS_WILD_GARLIC).add(Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.DARK_FOREST, Biomes.MEADOW);
                tag(HAS_WILD_THYME).add(Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.SUNFLOWER_PLAINS);
                tag(HAS_WILD_CHESTNUT).add(Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.DARK_FOREST, Biomes.WINDSWEPT_FOREST);
                tag(HAS_WILD_PLUM).add(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS);
                tag(HAS_WILD_BEANS).addTag(BiomeTags.IS_JUNGLE);
            }
        });
        BlockTagsProvider blockTags = generator.addProvider(server, new BlockTagsProvider(output, registries, KithPlants.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider lookup) {
                tag(BlockTags.CROPS).add(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get());
                tag(BlockTags.MAINTAINS_FARMLAND).add(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get());
                tag(BlockTags.CROPS).add(KithPlants.BEAN_PLANT.get());
                tag(BlockTags.MAINTAINS_FARMLAND).add(KithPlants.BEAN_PLANT.get());
                // A post with beans on it connects and takes a lead like any other
                tag(BlockTags.WOODEN_FENCES).add(KithPlants.BEAN_VINE.get());
                tag(Tags.Blocks.FENCES_WOODEN).add(KithPlants.BEAN_VINE.get());
                tag(BlockTags.MINEABLE_WITH_AXE).add(KithPlants.BEAN_VINE.get());
                tag(BlockTags.FLOWER_POTS).add(KithPlants.POTTED_THYME.get());
                // The trunk isn't in the tag for logs, or mods that fell whole trees would try to fell ours too
                tag(BlockTags.MINEABLE_WITH_AXE).add(KithPlants.TREE_TRUNK.get(), KithPlants.TREE_LIMB.get());
                tag(BlockTags.LEAVES).add(KithPlants.TREE_LEAVES.get());
                tag(BlockTags.MINEABLE_WITH_HOE).add(KithPlants.TREE_LEAVES.get());
            }
        });
        generator.addProvider(server, new ItemTagsProvider(output, registries, blockTags.contentsGetter(), KithPlants.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider lookup) {
                // Not for villagers: they plant without reading the strain
                tag(Tags.Items.SEEDS).add(KithPlants.CHILI_SEEDS.get(), KithPlants.GARLIC_SEEDS.get(), KithPlants.BEAN.get());
                tag(Foodways.THICKENERS).add(KithPlants.BEAN.get());
                tag(Foodways.NOT_CHOPPED).add(KithPlants.BEAN.get());
                tag(Foodways.HIDES_CLIMATE).add(KithPlants.GARLIC_ROASTED_BULB.get(), KithPlants.GARLIC_ROASTED_CLOVE.get(),
                        KithPlants.THYME_SPRIG.get(), KithPlants.DRIED_THYME.get(), KithPlants.GREEN_BEAN.get(),
                        KithPlants.ROASTED_CHESTNUT.get(), KithPlants.CHESTNUT_BRANCH.get(), KithPlants.PLUM_BRANCH.get(), KithPlants.PLUM_HALF.get());
                tag(CHESTNUTS).add(KithPlants.CHESTNUT.get());
                tag(NUTS).addTag(CHESTNUTS);
                tag(Tags.Items.FOODS_FRUIT).add(KithPlants.PLUM.get(), KithPlants.PLUM_HALF.get());
                tag(Foodways.HOT_FOODS).add(KithPlants.ROASTED_CHESTNUT.get());
                tag(Tags.Items.CROPS).add(KithPlants.CHILI.get(), KithPlants.GARLIC_BULB.get(), KithPlants.BEAN.get());
                tag(Tags.Items.FOODS_VEGETABLE).add(KithPlants.GREEN_BEAN.get(), KithPlants.CHILI.get(), KithPlants.GARLIC_SCAPE.get());
            }
        });
        generator.addProvider(server, new DataMapProvider(output, registries) {
            @Override
            protected void gather(HolderLookup.Provider lookup) {
                builder(Foodways.INGREDIENT)
                        .add(KithPlants.CHILI, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, 2, 10), false)
                        .add(KithPlants.GARLIC_CLOVE, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, 2, 5), false)
                        .add(KithPlants.GARLIC_ROASTED_CLOVE, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, Flavor.SWEET, 5), false)
                        .add(KithPlants.GARLIC_SCAPE, FoodIngredient.of(Part.SIDE, Flavor.SPICY, 1, 20), false)
                        .add(KithPlants.THYME_SPRIG, FoodIngredient.of(Part.ACCENT, Flavor.BITTER, 2, ThymeLooks.WEIGHT), false)
                        .add(KithPlants.DRIED_THYME, FoodIngredient.of(Part.ACCENT, Flavor.BITTER, 2, ThymeLooks.WEIGHT), false);
                builder(Foodways.INGREDIENT)
                        .add(KithPlants.CHESTNUT, FoodIngredient.of(Part.SIDE, Flavor.SWEET, 1, 10), false)
                        .add(KithPlants.ROASTED_CHESTNUT, FoodIngredient.of(Part.SIDE, Flavor.SWEET, 1, 10), false)
                        .add(KithPlants.PLUM, FoodIngredient.of(Part.SIDE, Flavor.SWEET, 1, 10), false)
                        .add(KithPlants.BEAN, FoodIngredient.plain(Part.MAIN, BeanLooks.weight(Looks.WILD)), false)
                        .add(KithPlants.GREEN_BEAN, FoodIngredient.of(Part.SIDE, Flavor.SWEET, 1, BeanLooks.POD_WEIGHT), false);
                builder(NeoForgeDataMaps.COMPOSTABLES)
                        .add(KithPlants.CHESTNUT, new Compostable(0.3F), false)
                        .add(KithPlants.ROASTED_CHESTNUT, new Compostable(0.3F), false)
                        .add(KithPlants.CHESTNUT_BRANCH, new Compostable(0.3F), false)
                        .add(KithPlants.PLUM, new Compostable(0.65F), false)
                        .add(KithPlants.PLUM_HALF, new Compostable(0.3F), false)
                        .add(KithPlants.PLUM_PIT, new Compostable(0.3F), false)
                        .add(KithPlants.PLUM_BRANCH, new Compostable(0.3F), false)
                        .add(KithPlants.BEAN, new Compostable(0.3F), false)
                        .add(KithPlants.GREEN_BEAN, new Compostable(0.65F), false)
                        .add(KithPlants.CHILI, new Compostable(0.65F), false)
                        .add(KithPlants.CHILI_SEEDS, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_BULB, new Compostable(0.65F), false)
                        .add(KithPlants.GARLIC_CLOVE, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_ROASTED_BULB, new Compostable(0.65F), false)
                        .add(KithPlants.GARLIC_ROASTED_CLOVE, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_SEEDS, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_SCAPE, new Compostable(0.3F), false)
                        .add(KithPlants.THYME_SPRIG, new Compostable(0.3F), false)
                        .add(KithPlants.DRIED_THYME, new Compostable(0.3F), false);
            }
        });
        generator.addProvider(server, new RecipeProvider(output, registries) {
            @Override
            protected void buildRecipes(RecipeOutput recipes) {
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, KithPlants.CHILI_SEEDS, ChiliBlock.SEEDS_IN_CHILI)
                        .requires(KithPlants.CHILI)
                        .unlockedBy("has_chili", has(KithPlants.CHILI))
                        .save(TakeApartRecipe.wrap(recipes));
                // The count is that of a wild bulb in a good place. The recipe goes by what is in the bulb
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, KithPlants.GARLIC_CLOVE, GarlicLooks.bredCloves(Looks.WILD))
                        .requires(KithPlants.GARLIC_BULB)
                        .unlockedBy("has_garlic_bulb", has(KithPlants.GARLIC_BULB))
                        .save(TakeApartRecipe.wrap(recipes));
                // The serializer here only picks the page of the recipe book
                SimpleCookingRecipeBuilder.generic(Ingredient.of(KithPlants.GARLIC_BULB), RecipeCategory.FOOD, KithPlants.GARLIC_ROASTED_BULB,
                                0, KithPlants.CAMPFIRE_TIME, RecipeSerializer.CAMPFIRE_COOKING_RECIPE, RoastingRecipe::new)
                        .unlockedBy("has_garlic_bulb", has(KithPlants.GARLIC_BULB))
                        .save(recipes);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, KithPlants.GARLIC_ROASTED_CLOVE, GarlicLooks.bredCloves(Looks.WILD))
                        .requires(KithPlants.GARLIC_ROASTED_BULB)
                        .unlockedBy("has_garlic_roasted_bulb", has(KithPlants.GARLIC_ROASTED_BULB))
                        .save(TakeApartRecipe.wrap(recipes));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, KithPlants.PLUM_HALF, 2)
                        .requires(KithPlants.PLUM)
                        .unlockedBy("has_plum", has(KithPlants.PLUM))
                        .save(TakeApartRecipe.wrap(recipes));
                ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, KithPlants.BEAN_BAG)
                        .pattern(" S ").pattern("W W").pattern(" W ")
                        .define('S', Tags.Items.STRINGS).define('W', ItemTags.WOOL)
                        .unlockedBy("has_bean", has(KithPlants.BEAN))
                        .save(recipes);
                SimpleCookingRecipeBuilder.generic(Ingredient.of(KithPlants.CHESTNUT), RecipeCategory.FOOD, new ItemStack(KithPlants.ROASTED_CHESTNUT.get()),
                                ROASTING_EXPERIENCE, KithPlants.CHESTNUT_TIME, RecipeSerializer.CAMPFIRE_COOKING_RECIPE, RoastingRecipe::new)
                        .unlockedBy("has_chestnut", has(KithPlants.CHESTNUT))
                        .save(recipes);
            }
        });
        generator.addProvider(server, new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(PlantLoot::new, LootContextParamSets.BLOCK)), registries));
    }

    private static RegistrySetBuilder worldgen() {
        return new RegistrySetBuilder()
                .add(Registries.CONFIGURED_FEATURE, context -> {
                    BlockColumnConfiguration plant = new BlockColumnConfiguration(
                            List.of(layer(ChiliPart.LOWER), layer(ChiliPart.UPPER)),
                            Direction.UP, BlockPredicate.ONLY_IN_AIR_PREDICATE, false);
                    context.register(WILD_CHILI, new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(24, 4, 2,
                            PlacementUtils.filtered(Feature.BLOCK_COLUMN, plant, BlockPredicate.allOf(
                                    BlockPredicate.ONLY_IN_AIR_PREDICATE,
                                    BlockPredicate.matchesTag(Vec3i.ZERO.above(), BlockTags.AIR),
                                    BlockPredicate.matchesTag(Vec3i.ZERO.below(), BlockTags.DIRT))))));
                    // Ripe or in flower. The block fills itself when the world makes it
                    context.register(WILD_GARLIC, new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(20, 4, 2,
                            PlacementUtils.filtered(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(BlockStateProvider.simple(KithPlants.GARLIC_PLANT.get())),
                                    BlockPredicate.allOf(BlockPredicate.ONLY_IN_AIR_PREDICATE,
                                            BlockPredicate.matchesTag(Vec3i.ZERO.below(), BlockTags.DIRT))))));
                    // Here too the block says what it is like
                    BlockState thyme = KithPlants.THYME_BUSH.get().defaultBlockState();
                    context.register(WILD_THYME, new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(18, 4, 2,
                            PlacementUtils.filtered(Feature.SIMPLE_BLOCK, new SimpleBlockConfiguration(BlockStateProvider.simple(thyme)),
                                    BlockPredicate.allOf(BlockPredicate.ONLY_IN_AIR_PREDICATE, BlockPredicate.wouldSurvive(thyme, Vec3i.ZERO))))));
                    context.register(WILD_CHESTNUT, new ConfiguredFeature<>(KithPlants.WILD_TREE.get(), new WildTreeFeature.Config(TreeKind.CHESTNUT)));
                    context.register(WILD_PLUM, new ConfiguredFeature<>(KithPlants.WILD_TREE.get(), new WildTreeFeature.Config(TreeKind.PLUM)));
                    // The foot fills itself when the world makes it. In a jungle there is often no room for all of it
                    context.register(WILD_BEANS, new ConfiguredFeature<>(Feature.RANDOM_PATCH, new RandomPatchConfiguration(40, 5, 3,
                            PlacementUtils.filtered(Feature.BLOCK_COLUMN, new BlockColumnConfiguration(
                                            IntStream.range(0, BeanLooks.TALLEST).mapToObj(PlantsData::beans).toList(), Direction.UP, BlockPredicate.ONLY_IN_AIR_PREDICATE, false),
                                    BlockPredicate.allOf(BlockPredicate.ONLY_IN_AIR_PREDICATE,
                                            BlockPredicate.matchesTag(Vec3i.ZERO.above(), BlockTags.AIR), BlockPredicate.matchesTag(Vec3i.ZERO.above(2), BlockTags.AIR),
                                            BlockPredicate.matchesTag(Vec3i.ZERO.below(), BlockTags.DIRT))))));
                })
                .add(Registries.PLACED_FEATURE, context -> {
                    context.register(WILD_CHESTNUT_TREE, tree(context, WILD_CHESTNUT, CHUNKS_PER_CHESTNUT));
                    context.register(WILD_PLUM_TREE, tree(context, WILD_PLUM, CHUNKS_PER_PLUM));
                    context.register(WILD_CHILI_PATCH, patch(context, WILD_CHILI));
                    context.register(WILD_GARLIC_PATCH, patch(context, WILD_GARLIC));
                    context.register(WILD_THYME_PATCH, patch(context, WILD_THYME));
                    context.register(WILD_BEAN_PATCH, new PlacedFeature(context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(WILD_BEANS),
                            // On the ground, because most of a jungle is under leaves
                            List.of(RarityFilter.onAverageOnceEvery(CHUNKS_PER_BEANS), InSquarePlacement.spread(),
                                    HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES), BiomeFilter.biome())));
                })
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, context -> {
                    // Before the other trees, which would leave no room in a forest
                    context.register(ADD_WILD_CHESTNUT, addTo(context, HAS_WILD_CHESTNUT, WILD_CHESTNUT_TREE, GenerationStep.Decoration.LOCAL_MODIFICATIONS));
                    context.register(ADD_WILD_PLUM, addTo(context, HAS_WILD_PLUM, WILD_PLUM_TREE, GenerationStep.Decoration.LOCAL_MODIFICATIONS));
                    context.register(ADD_WILD_CHILI, addTo(context, HAS_WILD_CHILI, WILD_CHILI_PATCH));
                    context.register(ADD_WILD_GARLIC, addTo(context, HAS_WILD_GARLIC, WILD_GARLIC_PATCH));
                    context.register(ADD_WILD_THYME, addTo(context, HAS_WILD_THYME, WILD_THYME_PATCH));
                    context.register(ADD_WILD_BEANS, addTo(context, HAS_WILD_BEANS, WILD_BEAN_PATCH));
                });
    }

    private static PlacedFeature tree(BootstrapContext<PlacedFeature> context, ResourceKey<ConfiguredFeature<?, ?>> tree, int chunks) {
        return new PlacedFeature(context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(tree),
                List.of(RarityFilter.onAverageOnceEvery(chunks), InSquarePlacement.spread(),
                        PlacementUtils.HEIGHTMAP_WORLD_SURFACE, BiomeFilter.biome()));
    }

    private static PlacedFeature patch(BootstrapContext<PlacedFeature> context, ResourceKey<ConfiguredFeature<?, ?>> plants) {
        return new PlacedFeature(context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(plants),
                List.of(RarityFilter.onAverageOnceEvery(CHUNKS_PER_PATCH), InSquarePlacement.spread(),
                        PlacementUtils.HEIGHTMAP_WORLD_SURFACE, BiomeFilter.biome()));
    }

    private static BiomeModifier addTo(BootstrapContext<BiomeModifier> context, TagKey<Biome> biomes, ResourceKey<PlacedFeature> patch) {
        return addTo(context, biomes, patch, GenerationStep.Decoration.VEGETAL_DECORATION);
    }

    private static BiomeModifier addTo(BootstrapContext<BiomeModifier> context, TagKey<Biome> biomes, ResourceKey<PlacedFeature> patch, GenerationStep.Decoration step) {
        return new BiomeModifiers.AddFeaturesBiomeModifier(context.lookup(Registries.BIOME).getOrThrow(biomes),
                HolderSet.direct(context.lookup(Registries.PLACED_FEATURE).getOrThrow(patch)), step);
    }

    /** Wild plants are ripe, and suit the place they grow in. */
    private static BlockColumnConfiguration.Layer layer(ChiliPart part) {
        return BlockColumnConfiguration.layer(ConstantInt.of(1), BlockStateProvider.simple(KithPlants.CHILI_PLANT.get()
                .getStateForAge(ChiliBlock.RIPE).setValue(ChiliBlock.PART, part)));
    }

    private static BlockColumnConfiguration.Layer beans(int section) {
        return BlockColumnConfiguration.layer(ConstantInt.of(1), BlockStateProvider.simple(KithPlants.BEAN_PLANT.get().defaultBlockState()
                .setValue(BeanPlantBlock.ON_SAPLING, true).setValue(BeanPart.SECTION, section)));
    }

    private static class PlantLoot extends BlockLootSubProvider {

        PlantLoot(HolderLookup.Provider registries) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        }

        @Override
        protected void generate() {
            add(KithPlants.CHILI_PLANT.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(ChiliBlock.HARVEST))));
            add(KithPlants.GARLIC_PLANT.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(GarlicBlock.HARVEST))));
            add(KithPlants.THYME_BUSH.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(ThymeBlock.HARVEST))));
            add(KithPlants.THYME_BUNCH.get(), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(ThymeBlock.HARVEST))));
            add(KithPlants.POTTED_THYME.get(), createSingleItemTable(Blocks.FLOWER_POT)
                    .withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(ThymeBlock.HARVEST))));
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return List.of(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get(), KithPlants.THYME_BUSH.get(),
                    KithPlants.THYME_BUNCH.get(), KithPlants.POTTED_THYME.get());
        }
    }
}
