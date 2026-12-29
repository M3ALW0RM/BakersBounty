package com.mcmodders.foodways;

import com.mcmodders.foodways.meal.MealEffects;
import com.mcmodders.foodways.meal.SettingBlock;
import com.mcmodders.foodways.meal.SettingBlockEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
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

    /** Foods that make a meal a hot supper. */
    public static final TagKey<Item> HOT_FOODS = TagKey.create(Registries.ITEM, id("hot_foods"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** Food set out for a meal. */
    public static final DeferredBlock<SettingBlock> SETTING = BLOCKS.registerBlock("setting", SettingBlock::new,
            BlockBehaviour.Properties.of().sound(SoundType.WOOD).instabreak().noCollission().noOcclusion()
                    .noLootTable().pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SettingBlockEntity>> SETTING_ENTITY =
            BLOCK_ENTITIES.register("setting", () -> BlockEntityType.Builder.of(SettingBlockEntity::new, SETTING.get()).build(null));

    public Foodways(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MealEffects.EFFECTS.register(modEventBus);
        modEventBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(INGREDIENT));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
