package com.mcmodders.foodways.datagen;

import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import com.mcmodders.foodways.feast.Feasts;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.mcmodders.foodways.Flavor.*;

/** What Minecraft's own ingredients taste of and weigh. Food mods describe theirs in the same data map. */
@EventBusSubscriber(modid = Foodways.MODID)
public class FoodwaysData extends DataMapProvider {

    protected FoodwaysData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(),
                new FoodwaysData(event.getGenerator().getPackOutput(), event.getLookupProvider()));
        event.getGenerator().addProvider(event.includeServer(), new ItemTagsProvider(event.getGenerator().getPackOutput(),
                event.getLookupProvider(), CompletableFuture.completedFuture(TagsProvider.TagLookup.empty()),
                Foodways.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                tag(Foodways.NOT_CHOPPED).add(Items.HONEY_BOTTLE, Items.SUGAR, Items.EGG);
                tag(Foodways.THICKENERS).add(Items.POTATO, Items.BAKED_POTATO);
                tag(Foodways.DISSOLVES).add(Items.HONEY_BOTTLE, Items.SUGAR, Items.COCOA_BEANS);
                tag(Tags.Items.FOODS_SOUP).add(Foodways.STEW.get());
                tag(Foodways.HOT_FOODS).add(Items.BAKED_POTATO).addTags(Tags.Items.FOODS_SOUP,
                        Tags.Items.FOODS_COOKED_MEAT, Tags.Items.FOODS_COOKED_FISH);
                tag(Foodways.MEAT).add(Items.RABBIT_STEW).addTags(Tags.Items.FOODS_RAW_MEAT, Tags.Items.FOODS_COOKED_MEAT);
                tag(Foodways.FISH).addTags(Tags.Items.FOODS_RAW_FISH, Tags.Items.FOODS_COOKED_FISH);
                tag(Foodways.FRUIT).addTags(Tags.Items.FOODS_FRUIT, Tags.Items.FOODS_BERRY);
                tag(Foodways.VEGETABLES).add(Items.BAKED_POTATO, Items.PUMPKIN, Items.BEETROOT_SOUP, Items.MUSHROOM_STEW, Items.RABBIT_STEW).addTag(Tags.Items.FOODS_VEGETABLE);
            }
        });
        event.getGenerator().addProvider(event.includeServer(), new BlockTagsProvider(event.getGenerator().getPackOutput(),
                event.getLookupProvider(), Foodways.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                tag(BlockTags.MINEABLE_WITH_PICKAXE).add(Feasts.TRIANGLE.get());
                tag(BlockTags.MINEABLE_WITH_AXE).add(Foodways.STEW_POT.get(), Foodways.SOUL_STEW_POT.get());
                // So that they can be lit and put out in all the ways that campfires can
                tag(BlockTags.CAMPFIRES).add(Foodways.STEW_POT.get(), Foodways.SOUL_STEW_POT.get());
            }
        });
    }

    @Override
    protected void gather(HolderLookup.Provider registries) {
        FeastData.addGuests(builder(Feasts.GUEST));

        add(Items.HONEY_BOTTLE, FoodIngredient.of(Part.ACCENT, SWEET, 2, 20));
        add(Items.SUGAR, FoodIngredient.of(Part.ACCENT, SWEET, 1, 10));
        add(Items.COCOA_BEANS, FoodIngredient.of(Part.ACCENT, BITTER, 2, 10));
        add(Items.CRIMSON_FUNGUS, FoodIngredient.of(Part.ACCENT, SPICY, 2, 10));

        add(Items.APPLE, FoodIngredient.of(Part.SIDE, SWEET, SOUR, 40));
        add(Items.SWEET_BERRIES, FoodIngredient.of(Part.SIDE, SOUR, BITTER, 40));
        add(Items.GLOW_BERRIES, FoodIngredient.of(Part.SIDE, SOUR, 1, 40));
        add(Items.MELON_SLICE, FoodIngredient.of(Part.SIDE, SWEET, 1, 40));
        add(Items.CARROT, FoodIngredient.of(Part.SIDE, SWEET, 1, 40));
        add(Items.BEETROOT, FoodIngredient.of(Part.SIDE, SWEET, BITTER, 20));
        add(Items.PUMPKIN, FoodIngredient.of(Part.SIDE, SWEET, 1, 80));
        add(Items.KELP, FoodIngredient.of(Part.SIDE, SALTY, 1, 20));
        add(Items.DRIED_KELP, FoodIngredient.of(Part.SIDE, BITTER, 1, 20));
        add(Items.DANDELION, FoodIngredient.of(Part.SIDE, BITTER, 1, 20));
        add(Items.PUMPKIN_SEEDS, FoodIngredient.plain(Part.SIDE, 20));
        add(Items.MELON_SEEDS, FoodIngredient.plain(Part.SIDE, 20));

        add(Items.BROWN_MUSHROOM, FoodIngredient.of(Part.MAIN, BITTER, SALTY, 20));
        add(Items.RED_MUSHROOM, FoodIngredient.of(Part.MAIN, SALTY, 1, 20));
        add(Items.EGG, FoodIngredient.plain(Part.MAIN, 40));
        add(Items.POTATO, FoodIngredient.plain(Part.SIDE, 60));
        add(Items.BAKED_POTATO, FoodIngredient.plain(Part.SIDE, 60));

        // Meat and fish weigh enough that every portion of them is about as filling
        for (Item beef : List.of(Items.BEEF, Items.COOKED_BEEF)) {
            add(beef, FoodIngredient.of(Part.MAIN, SALTY, 1, 80));
        }
        for (Item pork : List.of(Items.PORKCHOP, Items.COOKED_PORKCHOP)) {
            add(pork, FoodIngredient.of(Part.MAIN, SWEET, 1, 80));
        }
        for (Item mutton : List.of(Items.MUTTON, Items.COOKED_MUTTON)) {
            add(mutton, FoodIngredient.of(Part.MAIN, BITTER, 1, 60));
        }
        for (Item salmon : List.of(Items.SALMON, Items.COOKED_SALMON)) {
            add(salmon, FoodIngredient.of(Part.MAIN, SALTY, 1, 60));
        }
        for (Item plain : List.of(Items.CHICKEN, Items.COOKED_CHICKEN, Items.RABBIT, Items.COOKED_RABBIT, Items.COD, Items.COOKED_COD)) {
            add(plain, FoodIngredient.plain(Part.MAIN, 60));
        }
    }

    @SuppressWarnings("deprecation")
    private void add(Item item, FoodIngredient ingredient) {
        builder(Foodways.INGREDIENT).add(item.builtInRegistryHolder(), ingredient, false);
    }
}
