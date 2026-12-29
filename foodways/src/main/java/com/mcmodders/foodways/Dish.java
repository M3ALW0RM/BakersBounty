package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The ingredients of a food, in the order they went in. Kept as ids, so that food survives the removal of the mod
 * an ingredient came from.
 */
public record Dish(List<ResourceLocation> ingredients) {

    public static final int MAX_INGREDIENTS = 6;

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

    /** How strong each flavor is, strongest first. On a tie, the one that went in first leads. */
    public Map<Flavor, Integer> flavors() {
        Map<Flavor, Integer> counted = new LinkedHashMap<>();
        for (FoodIngredient ingredient : described()) {
            ingredient.flavor().ifPresent(flavor -> counted.merge(flavor, ingredient.dots(), Integer::sum));
            ingredient.secondFlavor().ifPresent(flavor -> counted.merge(flavor, 1, Integer::sum));
        }

        // The sort is stable, which settles ties
        List<Flavor> order = new ArrayList<>(counted.keySet());
        order.sort((a, b) -> counted.get(b) - counted.get(a));
        Map<Flavor, Integer> flavors = new LinkedHashMap<>();
        order.forEach(flavor -> flavors.put(flavor, counted.get(flavor)));
        return flavors;
    }

    /** The parts of a meal it covers. */
    public Set<Part> parts() {
        Set<Part> parts = EnumSet.noneOf(Part.class);
        described().forEach(ingredient -> parts.add(ingredient.part()));
        return parts;
    }

    private List<FoodIngredient> described() {
        return items().stream().map(FoodIngredient::get).filter(Objects::nonNull).toList();
    }
}
