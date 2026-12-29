package com.mcmodders.foodways;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The base mod under every Kith & Kitchen food mod. A food mod says what its ingredients taste of (the
 * {@link #INGREDIENT} data map) and which ones went into a food (the {@link #DISH} component). Neither gives an
 * effect: food on its own only feeds, or cooking would be potion making.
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

    public Foodways(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
        modEventBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(INGREDIENT));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
