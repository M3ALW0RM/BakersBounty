package com.mcmodders.kithplants.datagen;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import com.mcmodders.kithplants.RoastingRecipe;
import com.mcmodders.kithplants.TakeApartRecipe;
import com.mcmodders.kithplants.chili.ChiliBlock;
import com.mcmodders.kithplants.chili.ChiliPart;
import com.mcmodders.kithplants.garlic.GarlicBlock;
import com.mcmodders.kithplants.garlic.GarlicLooks;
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
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.BlockColumnConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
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

@EventBusSubscriber(modid = KithPlants.MODID)
public class PlantsData {

    /** Where chili grows wild. A list, because the climate can't tell a savanna from a desert. */
    private static final TagKey<Biome> HAS_WILD_CHILI = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_chili"));

    /** Where garlic does: the climate it suits, but not in every such place. */
    private static final TagKey<Biome> HAS_WILD_GARLIC = TagKey.create(Registries.BIOME, KithPlants.id("has_wild_garlic"));

    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_CHILI = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_chili"));
    private static final ResourceKey<PlacedFeature> WILD_CHILI_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_chili"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_CHILI = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_chili"));
    private static final ResourceKey<ConfiguredFeature<?, ?>> WILD_GARLIC = ResourceKey.create(Registries.CONFIGURED_FEATURE, KithPlants.id("wild_garlic"));
    private static final ResourceKey<PlacedFeature> WILD_GARLIC_PATCH = ResourceKey.create(Registries.PLACED_FEATURE, KithPlants.id("wild_garlic"));
    private static final ResourceKey<BiomeModifier> ADD_WILD_GARLIC = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, KithPlants.id("wild_garlic"));

    /** On average one patch in this many chunks. */
    private static final int CHUNKS_PER_PATCH = 12;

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
            }
        });
        BlockTagsProvider blockTags = generator.addProvider(server, new BlockTagsProvider(output, registries, KithPlants.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider lookup) {
                tag(BlockTags.CROPS).add(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get());
                tag(BlockTags.MAINTAINS_FARMLAND).add(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get());
            }
        });
        generator.addProvider(server, new ItemTagsProvider(output, registries, blockTags.contentsGetter(), KithPlants.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider lookup) {
                // Not for villagers: they plant without reading the strain
                tag(Tags.Items.SEEDS).add(KithPlants.CHILI_SEEDS.get(), KithPlants.GARLIC_SEEDS.get());
                tag(Foodways.NOT_PLANTABLE).add(KithPlants.GARLIC_ROASTED_BULB.get(), KithPlants.GARLIC_ROASTED_CLOVE.get());
                tag(Tags.Items.CROPS).add(KithPlants.CHILI.get(), KithPlants.GARLIC_BULB.get());
                tag(Tags.Items.FOODS_VEGETABLE).add(KithPlants.CHILI.get(), KithPlants.GARLIC_SCAPE.get());
            }
        });
        generator.addProvider(server, new DataMapProvider(output, registries) {
            @Override
            protected void gather(HolderLookup.Provider lookup) {
                builder(Foodways.INGREDIENT)
                        .add(KithPlants.CHILI, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, 2, 10), false)
                        .add(KithPlants.GARLIC_CLOVE, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, 2, 5), false)
                        .add(KithPlants.GARLIC_ROASTED_CLOVE, FoodIngredient.of(Part.ACCENT, Flavor.SPICY, Flavor.SWEET, 5), false)
                        .add(KithPlants.GARLIC_SCAPE, FoodIngredient.of(Part.SIDE, Flavor.SPICY, 1, 20), false);
                builder(NeoForgeDataMaps.COMPOSTABLES)
                        .add(KithPlants.CHILI, new Compostable(0.65F), false)
                        .add(KithPlants.CHILI_SEEDS, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_BULB, new Compostable(0.65F), false)
                        .add(KithPlants.GARLIC_CLOVE, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_ROASTED_BULB, new Compostable(0.65F), false)
                        .add(KithPlants.GARLIC_ROASTED_CLOVE, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_SEEDS, new Compostable(0.3F), false)
                        .add(KithPlants.GARLIC_SCAPE, new Compostable(0.3F), false);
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
                })
                .add(Registries.PLACED_FEATURE, context -> {
                    context.register(WILD_CHILI_PATCH, patch(context, WILD_CHILI));
                    context.register(WILD_GARLIC_PATCH, patch(context, WILD_GARLIC));
                })
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, context -> {
                    context.register(ADD_WILD_CHILI, addTo(context, HAS_WILD_CHILI, WILD_CHILI_PATCH));
                    context.register(ADD_WILD_GARLIC, addTo(context, HAS_WILD_GARLIC, WILD_GARLIC_PATCH));
                });
    }

    private static PlacedFeature patch(BootstrapContext<PlacedFeature> context, ResourceKey<ConfiguredFeature<?, ?>> plants) {
        return new PlacedFeature(context.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(plants),
                List.of(RarityFilter.onAverageOnceEvery(CHUNKS_PER_PATCH), InSquarePlacement.spread(),
                        PlacementUtils.HEIGHTMAP_WORLD_SURFACE, BiomeFilter.biome()));
    }

    private static BiomeModifier addTo(BootstrapContext<BiomeModifier> context, TagKey<Biome> biomes, ResourceKey<PlacedFeature> patch) {
        return new BiomeModifiers.AddFeaturesBiomeModifier(context.lookup(Registries.BIOME).getOrThrow(biomes),
                HolderSet.direct(context.lookup(Registries.PLACED_FEATURE).getOrThrow(patch)), GenerationStep.Decoration.VEGETAL_DECORATION);
    }

    /** Wild plants are ripe, and suit the place they grow in. */
    private static BlockColumnConfiguration.Layer layer(ChiliPart part) {
        return BlockColumnConfiguration.layer(ConstantInt.of(1), BlockStateProvider.simple(KithPlants.CHILI_PLANT.get()
                .getStateForAge(ChiliBlock.RIPE).setValue(ChiliBlock.PART, part)));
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
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return List.of(KithPlants.CHILI_PLANT.get(), KithPlants.GARLIC_PLANT.get());
        }
    }
}
