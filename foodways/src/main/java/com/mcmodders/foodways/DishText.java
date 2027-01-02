package com.mcmodders.foodways;

import com.mcmodders.foodways.stew.Dumpling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    /** The same for one that can go by another name than its kind, such as a bean that was bred into a chickpea. */
    public static Component nameInDish(Dish.Ingredient ingredient) {
        return ingredient.inDish().flatMap(InDish::called).<Component>map(Component::translatable)
                .orElseGet(() -> ingredient.item().map(DishText::nameInDish).orElse(Component.empty()));
    }

    /** One line for each different ingredient, such as "Ember (Chili) Spicy ■■■" or "Carrot ×2 Sweet ■■". */
    public static List<Component> listIngredients(Dish dish) {
        List<Component> lines = new ArrayList<>();
        Map<Dish.Ingredient, Integer> portions = new LinkedHashMap<>();
        dish.ingredients().forEach(ingredient -> portions.merge(ingredient, 1, Integer::sum));
        portions.forEach((ingredient, count) -> {
            ingredient.item().ifPresent(item -> {
                Component kind = item instanceof Dumpling dumpling ? dumpling.getName(ingredient) : nameInDish(ingredient);
                MutableComponent line = Component.empty().append(ingredient.variety()
                        .map(variety -> Component.translatable("ingredient.foodways.variety", variety, kind))
                        .orElseGet(kind::copy).withStyle(ChatFormatting.GRAY));
                List<Dish.Ingredient> additions = ingredient.additions();
                if (!additions.isEmpty()) {
                    line = Component.translatable("ingredient.foodways.with", line, list(additions)).withStyle(ChatFormatting.GRAY);
                }
                if (count > 1) {
                    line.append(Component.literal(" ×" + count).withStyle(ChatFormatting.GRAY));
                }
                Dish alone = new Dish(Collections.nCopies(count, ingredient));
                lines.add(alone.flavors().isEmpty() ? line : line.append(" ").append(describe(alone)));
            });
        });
        return lines;
    }

    /** "Honey", "Honey and Apple", "Honey, Apple, and Egg". */
    public static Component list(List<Dish.Ingredient> ingredients) {
        return listNames(ingredients.stream().filter(ingredient -> ingredient.item().isPresent()).map(DishText::nameInDish).toList());
    }

    /** The same for anything else that is listed in a name. */
    public static Component listNames(List<Component> names) {
        Component list = Component.empty();
        for (int i = 0; i < names.size(); i++) {
            String key = i < names.size() - 1 ? "next" : i == 1 ? "two" : "last";
            list = i == 0 ? names.get(i) : Component.translatable("list.foodways." + key, list, names.get(i));
        }
        return list;
    }
}
