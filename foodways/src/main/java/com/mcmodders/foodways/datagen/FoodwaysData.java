package com.mcmodders.foodways.datagen;

import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.concurrent.CompletableFuture;

import static com.mcmodders.foodways.Flavor.*;

/** What Minecraft's own ingredients taste of. Food mods describe theirs in the same data map. */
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
                tag(Foodways.HOT_FOODS).add(Items.BAKED_POTATO).addTags(Tags.Items.FOODS_SOUP,
                        Tags.Items.FOODS_COOKED_MEAT, Tags.Items.FOODS_COOKED_FISH);
            }
        });
    }

    @Override
    protected void gather(HolderLookup.Provider registries) {
        add(Items.HONEY_BOTTLE, FoodIngredient.of(Part.ACCENT, SWEET, 2, 4));
        add(Items.SUGAR, FoodIngredient.of(Part.ACCENT, SWEET, 1, 2));
        add(Items.COCOA_BEANS, FoodIngredient.of(Part.ACCENT, BITTER, 2, 2));
        add(Items.CRIMSON_FUNGUS, FoodIngredient.of(Part.ACCENT, SPICY, 2, 2));

        add(Items.APPLE, FoodIngredient.of(Part.SIDE, SWEET, SOUR, 2));
        add(Items.SWEET_BERRIES, FoodIngredient.of(Part.SIDE, SOUR, BITTER, 2));
        add(Items.GLOW_BERRIES, FoodIngredient.of(Part.SIDE, SOUR, 1, 2));
        add(Items.MELON_SLICE, FoodIngredient.of(Part.SIDE, SWEET, 1, 2));
        add(Items.CARROT, FoodIngredient.of(Part.SIDE, SWEET, 1, 2));
        add(Items.BEETROOT, FoodIngredient.of(Part.SIDE, SWEET, BITTER, 1));
        add(Items.PUMPKIN, FoodIngredient.of(Part.SIDE, SWEET, 1, 4));
        add(Items.KELP, FoodIngredient.of(Part.SIDE, SALTY, 1, 1));
        add(Items.DRIED_KELP, FoodIngredient.of(Part.SIDE, BITTER, 1, 1));
        add(Items.DANDELION, FoodIngredient.of(Part.SIDE, BITTER, 1, 1));
        add(Items.PUMPKIN_SEEDS, FoodIngredient.plain(Part.SIDE, 1));
        add(Items.MELON_SEEDS, FoodIngredient.plain(Part.SIDE, 1));

        add(Items.BROWN_MUSHROOM, FoodIngredient.of(Part.MAIN, BITTER, SALTY, 1));
        add(Items.EGG, FoodIngredient.plain(Part.MAIN, 2));
    }

    @SuppressWarnings("deprecation")
    private void add(Item item, FoodIngredient ingredient) {
        builder(Foodways.INGREDIENT).add(item.builtInRegistryHolder(), ingredient, false);
    }
}
