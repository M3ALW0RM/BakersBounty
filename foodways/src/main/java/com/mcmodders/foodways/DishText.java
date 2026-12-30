package com.mcmodders.foodways;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;

/** How dishes and ingredients are described, the same way in every food mod. */
public final class DishText {

    private DishText() {
    }

    /** What an ingredient tastes of, such as "Sour ■■ Bitter ■". */
    public static Component describe(FoodIngredient ingredient) {
        return describe(ingredient, ingredient.dots());
    }

    /** The same, but with its main flavor this strong. */
    public static Component describe(FoodIngredient ingredient, int dots) {
        MutableComponent flavors = ingredient.flavor().filter(flavor -> dots > 0)
                .map(flavor -> flavor.describe(dots))
                .orElseGet(() -> Component.translatable("flavor.foodways.none").withStyle(ChatFormatting.GRAY));
        ingredient.secondFlavor().ifPresent(flavor -> flavors.append(" ").append(flavor.describe(1)));
        return flavors;
    }

    /** What a dish tastes of, strongest first. */
    public static Component describe(Dish dish) {
        MutableComponent flavors = Component.empty();
        dish.flavors().forEach((flavor, dots) -> flavors.append(flavors.getSiblings().isEmpty() ? "" : " ").append(flavor.describe(dots)));
        return flavors.getSiblings().isEmpty()
                ? Component.translatable("flavor.foodways.none").withStyle(ChatFormatting.GRAY) : flavors;
    }

    /** The ingredient as a word in a dish's name: "Honey", not "Honey Bottle". */
    public static Component nameInDish(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return Component.translatableWithFallback("ingredient." + id.getNamespace() + "." + id.getPath(),
                item.getDescription().getString());
    }

    /** "Honey", "Honey and Apple", "Honey, Apple and Egg". */
    public static Component list(List<Item> items) {
        Component list = Component.empty();
        for (int i = 0; i < items.size(); i++) {
            Component name = nameInDish(items.get(i));
            list = i == 0 ? name : Component.translatable(i == items.size() - 1 ? "list.foodways.last" : "list.foodways.next", list, name);
        }
        return list;
    }
}
