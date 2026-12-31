package com.mcmodders.bakersbounty.datagen;

import com.mcmodders.bakersbounty.BakersBounty;
import com.mcmodders.bakersbounty.blockentities.StoneOvenBlockEntity;
import com.mcmodders.bakersbounty.dough.Grain;
import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mcmodders.foodways.Foodways;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = BakersBounty.MODID)
public class DataGenerators {

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput packOutput = generator.getPackOutput();
        CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();

        // Add loot table provider with correct signature
        generator.addProvider(event.includeServer(), new LootTableProvider(
                packOutput,
                Collections.emptySet(), // Set of loot table resource keys (empty for auto-detection)
                List.of(new LootTableProvider.SubProviderEntry(
                        ModBlockLootTableProvider::new,
                        LootContextParamSets.BLOCK
                )),
                lookupProvider
        ));

        // Add recipe provider
        generator.addProvider(event.includeServer(), new ModRecipeProvider(packOutput, lookupProvider));

        generator.addProvider(event.includeServer(), new ModDataMapProvider(packOutput, lookupProvider));

        BlockTagsProvider blockTags = generator.addProvider(event.includeServer(),
                new BlockTagsProvider(packOutput, lookupProvider, BakersBounty.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                // Without this a pickaxe is slow, and the block doesn't drop
                tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.QUERN.get(), ModBlocks.STONE_OVEN.get());
            }
        });

        generator.addProvider(event.includeServer(), new ItemTagsProvider(packOutput, lookupProvider,
                blockTags.contentsGetter(), BakersBounty.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(HolderLookup.Provider registries) {
                ModItems.ITEMS.getEntries().stream().map(DeferredHolder::get).filter(BreadItem.class::isInstance)
                        .forEach(tag(Tags.Items.FOODS_BREAD)::add);
                for (Grain grain : Grain.values()) {
                    tag(Foodways.THICKENERS).add(grain.getFlour());
                    tag(Foodways.DISSOLVES).add(grain.getFlour());
                }
                tag(StoneOvenBlockEntity.FUEL).addTags(ItemTags.LOGS_THAT_BURN, ItemTags.COALS);
            }
        });
    }
}