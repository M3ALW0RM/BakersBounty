package com.mcmodders.foodways;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/** How dishes and ingredients are described, the same way in every food mod. */
public final class DishText {

    private DishText() {
    }

    /** The part and flavors of an ingredient, such as "Side | Sour ■■ Bitter ■". */
    public static Component describe(FoodIngredient ingredient) {
        MutableComponent flavors = ingredient.flavor()
                .map(flavor -> flavor.describe(ingredient.dots()))
                .orElseGet(() -> Component.translatable("flavor.foodways.none"));
        ingredient.secondFlavor().ifPresent(flavor -> flavors.append(" ").append(flavor.describe(1)));
        return Component.translatable("tooltip.foodways.ingredient", ingredient.part().getName(), flavors)
                .withStyle(ChatFormatting.GRAY);
    }

    /** What a dish tastes of, what sets how long it lasts, and what it does: one line each. */
    public static List<Component> describe(Dish dish) {
        Dish.Reading reading = dish.read();
        List<Component> lines = new ArrayList<>();
        if (reading.lead() == null) {
            lines.add(Component.translatable("tooltip.foodways.dish.plain").withStyle(ChatFormatting.GRAY));
            return lines;
        }

        MutableComponent flavors = Component.empty();
        reading.dots().forEach((flavor, dots) -> flavors.append(flavors.getSiblings().isEmpty() ? "" : " ").append(flavor.describe(dots)));
        lines.add(flavors);

        for (Flavor flavor : reading.comforting()) {
            lines.add(Component.translatable("tooltip.foodways.dish.comfort", comfort(flavor, reading),
                    Component.translatable(flavor.getComfort().value().getDescriptionId() + ".description")).withStyle(ChatFormatting.GRAY));
        }

        MutableComponent parts = Component.empty();
        for (Part part : reading.parts()) {
            parts.append(parts.getSiblings().isEmpty() ? "" : " + ").append(part.getName());
        }
        lines.add(Component.translatable("tooltip.foodways.dish.parts", parts, reading.minutes()).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /** Only the comforts and their time, such as "Vitality 4:00 | Ferment 4:00". Empty if there are none. */
    public static Component comforts(Dish dish) {
        Dish.Reading reading = dish.read();
        MutableComponent line = Component.empty();
        for (Flavor flavor : reading.comforting()) {
            line.append(line.getSiblings().isEmpty() ? "" : " | ").append(comfort(flavor, reading));
        }
        return line;
    }

    private static Component comfort(Flavor flavor, Dish.Reading reading) {
        return Component.empty().append(flavor.getComfort().value().getDisplayName())
                .append(" " + reading.minutes() + ":00").withColor(flavor.getColor());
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
