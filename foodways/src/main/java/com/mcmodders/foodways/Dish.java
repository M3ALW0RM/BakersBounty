package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The ingredients of a food, in the order they went in. Kept as ids, so that food survives the removal of the mod
 * an ingredient came from.
 */
public record Dish(List<ResourceLocation> ingredients) {

    public static final int MAX_INGREDIENTS = 6;
    /** One dish is never a whole table. */
    private static final int MAX_PARTS = 3;
    private static final int MINUTES_PER_PART = 2;

    public static final Codec<Dish> CODEC =
            ResourceLocation.CODEC.sizeLimitedListOf(MAX_INGREDIENTS).xmap(Dish::new, Dish::ingredients);
    public static final StreamCodec<ByteBuf, Dish> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INGREDIENTS)).map(Dish::new, Dish::ingredients);

    public Dish {
        ingredients = List.copyOf(ingredients);
    }

    public static Dish of(List<Item> items) {
        return new Dish(items.stream().map(BuiltInRegistries.ITEM::getKey).toList());
    }

    public Dish with(Item item) {
        List<ResourceLocation> all = new ArrayList<>(ingredients);
        all.add(BuiltInRegistries.ITEM.getKey(item));
        return new Dish(all);
    }

    /** The ingredients that still exist. */
    public List<Item> items() {
        return ingredients.stream().flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream()).toList();
    }

    /**
     * What the dish tastes of and what it does.
     *
     * @param dots      how strong each flavor is, strongest first
     * @param lead      the strongest flavor, or null if there is none
     * @param undertone the next one, if it is at least half as strong
     * @param parts     the parts of a meal it covers
     */
    public record Reading(Map<Flavor, Integer> dots, @Nullable Flavor lead, @Nullable Flavor undertone, Set<Part> parts) {

        /** The flavors that give a comfort. The others are only a hint. */
        public List<Flavor> comforting() {
            return lead == null ? List.of() : undertone == null ? List.of(lead) : List.of(lead, undertone);
        }

        public int minutes() {
            return MINUTES_PER_PART * Math.min(parts.size(), MAX_PARTS);
        }
    }

    /** Counts the dots. On a tie, the flavor that went in first wins. */
    public Reading read() {
        Map<Flavor, Integer> counted = new LinkedHashMap<>();
        Set<Part> parts = EnumSet.noneOf(Part.class);
        for (Item item : items()) {
            FoodIngredient ingredient = FoodIngredient.get(item);
            if (ingredient != null) {
                parts.add(ingredient.part());
                ingredient.flavor().ifPresent(flavor -> counted.merge(flavor, ingredient.dots(), Integer::sum));
                ingredient.secondFlavor().ifPresent(flavor -> counted.merge(flavor, 1, Integer::sum));
            }
        }

        // The sort is stable, which settles ties
        List<Flavor> order = new ArrayList<>(counted.keySet());
        order.sort((a, b) -> counted.get(b) - counted.get(a));
        Map<Flavor, Integer> dots = new LinkedHashMap<>();
        order.forEach(flavor -> dots.put(flavor, counted.get(flavor)));

        Flavor lead = order.isEmpty() ? null : order.getFirst();
        Flavor undertone = order.size() > 1 && dots.get(order.get(1)) * 2 >= dots.get(lead) ? order.get(1) : null;
        return new Reading(dots, lead, undertone, parts);
    }
}
