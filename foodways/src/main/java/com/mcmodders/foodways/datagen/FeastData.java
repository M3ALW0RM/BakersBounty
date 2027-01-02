package com.mcmodders.foodways.datagen;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.feast.AddInvitationModifier;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.feast.GuestKind;
import com.mcmodders.foodways.feast.Like;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

import static net.minecraft.world.entity.npc.VillagerProfession.*;

/** What villagers like to eat and give at a feast, and how the things for one are made and found. */
@EventBusSubscriber(modid = Foodways.MODID)
public final class FeastData {

    /** In each chest of a village. */
    private static final float INVITATION_CHANCE = 0.2F;

    private record Guest(VillagerProfession profession, List<Like> likes, List<Give> gifts) {
        ResourceKey<LootTable> table() {
            return ResourceKey.create(Registries.LOOT_TABLE, Foodways.id("gifts/" + BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).getPath()));
        }
    }

    /** One of the things that a profession may give, more often the larger its weight. */
    private record Give(Item item, int min, int max, int weight) {
    }

    private static final List<Guest> GUESTS = List.of(
            guest(FARMER, Like.food(Tags.Items.FOODS_BREAD), give(Items.GOLDEN_CARROT, 2, 4, 3), give(Items.HAY_BLOCK, 1, 2, 2), give(Items.PUMPKIN_PIE, 1, 2, 2)),
            guest(FISHERMAN, Like.with(Foodways.FISH), give(Items.COOKED_SALMON, 2, 4, 3), give(Items.NAUTILUS_SHELL, 1, 1, 1), give(Items.INK_SAC, 2, 4, 2)),
            guest(SHEPHERD, Like.food(Tags.Items.FOODS_SOUP), give(Items.WHITE_WOOL, 3, 6, 3), give(Items.PAINTING, 1, 2, 2), give(Items.SHEARS, 1, 1, 1)),
            guest(FLETCHER, Like.with(Foodways.VEGETABLES), give(Items.ARROW, 8, 16, 3), give(Items.FEATHER, 4, 8, 2), give(Items.SPECTRAL_ARROW, 4, 8, 1)),
            guest(LIBRARIAN, Like.flavor(Flavor.SWEET), give(Items.BOOK, 2, 3, 3), give(Items.BOOKSHELF, 1, 1, 2), give(Items.LANTERN, 1, 2, 2)),
            guest(CARTOGRAPHER, Like.with(Foodways.FRUIT), give(Items.COMPASS, 1, 1, 2), give(Items.ITEM_FRAME, 1, 3, 3), give(Items.MAP, 1, 2, 3)),
            guest(CLERIC, Like.flavor(Flavor.SOUR), give(Items.LAPIS_LAZULI, 3, 6, 3), give(Items.GLOWSTONE, 1, 2, 2), give(Items.ENDER_PEARL, 1, 1, 1)),
            guest(ARMORER, Like.flavor(Flavor.SALTY), give(Items.IRON_INGOT, 1, 3, 3), give(Items.CHAIN, 2, 4, 2), give(Items.SHIELD, 1, 1, 1)),
            guest(WEAPONSMITH, Like.with(Foodways.MEAT), give(Items.IRON_INGOT, 1, 3, 3), give(Items.COAL, 4, 8, 2), give(Items.IRON_SWORD, 1, 1, 1)),
            guest(TOOLSMITH, Like.food(Foodways.HOT_FOODS), give(Items.IRON_INGOT, 1, 3, 3), give(Items.FLINT_AND_STEEL, 1, 1, 2), give(Items.IRON_PICKAXE, 1, 1, 1)),
            guest(BUTCHER, Like.with(Foodways.MEAT), give(Items.COOKED_PORKCHOP, 2, 4, 3), give(Items.COOKED_BEEF, 2, 4, 3), give(Items.RABBIT_STEW, 1, 1, 1)),
            guest(LEATHERWORKER, Like.flavor(Flavor.BITTER), give(Items.LEATHER, 2, 5, 4), give(Items.LEATHER_HORSE_ARMOR, 1, 1, 2), give(Items.SADDLE, 1, 1, 1)),
            guest(MASON, Like.food(Tags.Items.FOODS_BREAD), give(Items.BRICKS, 4, 8, 3), give(Items.TERRACOTTA, 4, 8, 2), give(Items.QUARTZ, 3, 6, 1)));

    private FeastData() {
    }

    private static Guest guest(VillagerProfession profession, Like like, Give... gifts) {
        return new Guest(profession, List.of(like), List.of(gifts));
    }

    private static Give give(Item item, int min, int max, int weight) {
        return new Give(item, min, max, weight);
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        var output = generator.getPackOutput();
        var registries = event.getLookupProvider();
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(Blocks::new, LootContextParamSets.BLOCK),
                new LootTableProvider.SubProviderEntry(Gifts::new, LootContextParamSets.GIFT)), registries));
        generator.addProvider(event.includeServer(), new GlobalLootModifierProvider(output, registries, Foodways.MODID) {
            @Override
            protected void start() {
                add("invitations_in_villages", new AddInvitationModifier(new LootItemCondition[0], "chests/village/", INVITATION_CHANCE));
            }
        });
        generator.addProvider(event.includeServer(), new RecipeProvider(output, registries) {
            @Override
            protected void buildRecipes(RecipeOutput recipes) {
                ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, Feasts.TRIANGLE_ITEM)
                        .pattern(" S ").pattern(" C ").pattern("C C")
                        .define('S', Tags.Items.STRINGS).define('C', Tags.Items.INGOTS_COPPER)
                        .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER)).save(recipes);
                ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, Feasts.BEATER)
                        .pattern(" C").pattern("S ")
                        .define('S', Tags.Items.RODS_WOODEN).define('C', Tags.Items.INGOTS_COPPER)
                        .unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER)).save(recipes);
            }
        });
    }

    /** For the provider of all data maps, because there can be only one. */
    static void addGuests(DataMapProvider.Builder<GuestKind, VillagerProfession> builder) {
        for (Guest guest : GUESTS) {
            builder.add(BuiltInRegistries.VILLAGER_PROFESSION.wrapAsHolder(guest.profession), new GuestKind(guest.likes, Optional.of(guest.table())), false);
        }
    }

    private static class Gifts implements LootTableSubProvider {

        private Gifts(HolderLookup.Provider registries) {
        }

        @Override
        public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
            for (Guest guest : GUESTS) {
                LootPool.Builder pool = LootPool.lootPool();
                guest.gifts.forEach(gift -> pool.add(LootItem.lootTableItem(gift.item).setWeight(gift.weight)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(gift.min, gift.max)))));
                output.accept(guest.table(), LootTable.lootTable().withPool(pool));
            }
        }
    }

    private static class Blocks extends BlockLootSubProvider {

        private Blocks(HolderLookup.Provider registries) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        }

        /** The triangle remembers its room. */
        @Override
        protected void generate() {
            add(Feasts.TRIANGLE.get(), LootTable.lootTable().withPool(applyExplosionCondition(Feasts.TRIANGLE, LootPool.lootPool()
                    .add(LootItem.lootTableItem(Feasts.TRIANGLE_ITEM)
                            .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(Feasts.ROOM.get()))))));
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return List.of(Feasts.TRIANGLE.get());
        }
    }
}
