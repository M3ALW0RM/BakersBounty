package com.mcmodders.foodways;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** How dishes and ingredients are described, the same way in every food mod. */
public final class DishText {

    private DishText() {
    }

    /** What an ingredient tastes of, such as "Sour ■■ Bitter ■". */
    public static Component describe(FoodIngredient ingredient) {
        return describe(ingredient, null);
    }

    /** The same, for one that differs from others of its kind if own isn't null. */
    public static Component describe(FoodIngredient ingredient, @Nullable InDish own) {
        int dots = own == null ? ingredient.dots() : own.dots();
        Optional<Flavor> second = own == null || own.secondFlavor().isEmpty() ? ingredient.secondFlavor() : own.secondFlavor();
        if (dots == 0 && second.isPresent()) {
            return second.get().describe(1);
        }
        MutableComponent flavors = ingredient.flavor().filter(flavor -> dots > 0)
                .map(flavor -> flavor.describe(dots))
                .orElseGet(() -> Component.translatable("flavor.foodways.none").withStyle(ChatFormatting.GRAY));
        second.ifPresent(flavor -> flavors.append(" ").append(flavor.describe(1)));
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

    /** One line for each ingredient, such as "Ember (Chili) Spicy ■■■". */
    public static List<Component> listIngredients(Dish dish) {
        List<Component> lines = new ArrayList<>();
        for (Dish.Ingredient ingredient : dish.ingredients()) {
            ingredient.item().ifPresent(item -> {
                Component kind = nameInDish(item);
                MutableComponent line = Component.empty().append(ingredient.variety()
                        .map(variety -> Component.translatable("ingredient.foodways.variety", variety, kind))
                        .orElseGet(kind::copy).withStyle(ChatFormatting.GRAY));
                Dish alone = new Dish(List.of(ingredient));
                lines.add(alone.flavors().isEmpty() ? line : line.append(" ").append(describe(alone)));
            });
        }
        return lines;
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
