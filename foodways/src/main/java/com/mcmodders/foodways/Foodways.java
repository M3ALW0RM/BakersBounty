package com.mcmodders.foodways;

import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.foodways.feast.Feasts;
import com.mcmodders.foodways.meal.MealEffects;
import com.mcmodders.foodways.meal.SettingBlock;
import com.mcmodders.foodways.meal.SettingBlockEntity;
import com.mcmodders.foodways.stew.StewItem;
import com.mcmodders.foodways.stew.StewPotBlock;
import com.mcmodders.foodways.stew.StewPotBlockEntity;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The base mod under every Kith & Kitchen food mod. A food mod says what its ingredients taste of (the
 * {@link #INGREDIENT} data map) and which ones went into a food (the {@link #DISH} component). Neither gives an
 * effect: food on its own only feeds, or cooking would be potion making. Effects come from a whole meal (see the meal
 * package).
 */
@Mod(Foodways.MODID)
public class Foodways {

    public static final String MODID = "foodways";

    /** What each item brings to a dish: data/foodways/data_maps/item/ingredient.json, in any mod or data pack. */
    public static final DataMapType<Item, FoodIngredient> INGREDIENT = DataMapType
            .builder(id("ingredient"), Registries.ITEM, FoodIngredient.CODEC)
            .synced(FoodIngredient.CODEC, false)
            .build();

    private static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** What a food is made of. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Dish>> DISH =
            DATA_COMPONENTS.registerComponentType("dish", builder -> builder
                    .persistent(Dish.CODEC)
                    .networkSynchronized(Dish.STREAM_CODEC));

    /**
     * Tells apart foods that are otherwise the same item, such as a soft and a crusty loaf. A meal counts them as
     * different foods. Foods without it are all one plain kind.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> VARIETY =
            DATA_COMPONENTS.registerComponentType("variety", builder -> builder
                    .persistent(Codec.string(1, 64))
                    .networkSynchronized(ByteBufCodecs.stringUtf8(64)));

    /** On a food that is shared by the slice: how many slices one is cut into. Other foods take a few bites. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SLICES =
            DATA_COMPONENTS.registerComponentType("slices", builder -> builder
                    .persistent(ExtraCodecs.POSITIVE_INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** On seeds and on the harvest they are taken from: what the plant passes on. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Strain>> STRAIN =
            DATA_COMPONENTS.registerComponentType("strain", builder -> builder
                    .persistent(Strain.CODEC)
                    .networkSynchronized(Strain.STREAM_CODEC));

    /** Grams of one item. Without it, an ingredient weighs what its data says. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WEIGHT =
            DATA_COMPONENTS.registerComponentType("weight", builder -> builder
                    .persistent(Weight.CODEC)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** On an ingredient that differs from others of its kind. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<InDish>> IN_DISH =
            DATA_COMPONENTS.registerComponentType("in_dish", builder -> builder
                    .persistent(InDish.CODEC)
                    .networkSynchronized(InDish.STREAM_CODEC));

    /** The item that a chopped ingredient was. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> CHOPPED_FROM =
            DATA_COMPONENTS.registerComponentType("chopped_from", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    public static final DeferredItem<ChoppedItem> CHOPPED = ITEMS.register("chopped",
            () -> new ChoppedItem(new Item.Properties().component(WEIGHT, Weight.STEP)));

    /** The one dish Foodways has itself, so that every food mod's ingredients can be cooked. */
    public static final DeferredItem<StewItem> STEW = ITEMS.register("stew",
            () -> new StewItem(new Item.Properties().stacksTo(1).food(StewItem.PLAIN)));

    /** Ingredients that nobody would call chopped, such as honey. */
    public static final TagKey<Item> NOT_CHOPPED = TagKey.create(Registries.ITEM, id("not_chopped"));

    /** What can turn a full soup into a stew. Any mod or datapack can add to it. */
    public static final TagKey<Item> THICKENERS = TagKey.create(Registries.ITEM, id("thickeners"));

    /** These leave no pieces in a stew. */
    public static final TagKey<Item> DISSOLVES = TagKey.create(Registries.ITEM, id("dissolves"));

    /** The climate their strain suits isn't shown: nothing can be planted from them, or it grows the same everywhere. */
    public static final TagKey<Item> HIDES_CLIMATE = TagKey.create(Registries.ITEM, id("hides_climate"));

    /** Foods that make a meal a hot supper. */
    public static final TagKey<Item> HOT_FOODS = TagKey.create(Registries.ITEM, id("hot_foods"));

    /** What guests at a feast like: these themselves, or dishes with them in it. */
    public static final TagKey<Item> MEAT = TagKey.create(Registries.ITEM, id("meat"));
    public static final TagKey<Item> FISH = TagKey.create(Registries.ITEM, id("fish"));
    public static final TagKey<Item> FRUIT = TagKey.create(Registries.ITEM, id("fruit"));
    public static final TagKey<Item> VEGETABLES = TagKey.create(Registries.ITEM, id("vegetables"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** Food set out for a meal. */
    public static final DeferredBlock<SettingBlock> SETTING = BLOCKS.registerBlock("setting", SettingBlock::new,
            BlockBehaviour.Properties.of().sound(SoundType.WOOD).instabreak().noCollission().noOcclusion()
                    .noLootTable().pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SettingBlockEntity>> SETTING_ENTITY =
            BLOCK_ENTITIES.register("setting", () -> BlockEntityType.Builder.of(SettingBlockEntity::new, SETTING.get()).build(null));

    /** A cauldron on a campfire, for stew. */
    public static final DeferredBlock<StewPotBlock> STEW_POT = BLOCKS.registerBlock("stew_pot",
            properties -> new StewPotBlock(Blocks.CAMPFIRE, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.CAMPFIRE));
    public static final DeferredBlock<StewPotBlock> SOUL_STEW_POT = BLOCKS.registerBlock("soul_stew_pot",
            properties -> new StewPotBlock(Blocks.SOUL_CAMPFIRE, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.SOUL_CAMPFIRE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StewPotBlockEntity>> STEW_POT_ENTITY =
            BLOCK_ENTITIES.register("stew_pot", () -> BlockEntityType.Builder.of(StewPotBlockEntity::new, STEW_POT.get(), SOUL_STEW_POT.get()).build(null));

    public Foodways(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MealEffects.EFFECTS.register(modEventBus);
        Feasts.register(modEventBus);
        modEventBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(INGREDIENT));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
