package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.stew.StewItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Something a guest likes to eat. Has one of these three.
 *
 * @param flavor food that tastes of it at all
 * @param food   the food itself, such as soup
 * @param with   the food itself or anything in it, such as meat
 */
public record Like(Optional<Flavor> flavor, Optional<TagKey<Item>> food, Optional<TagKey<Item>> with) {

    public static final Codec<Like> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Flavor.CODEC.optionalFieldOf("flavor").forGetter(Like::flavor),
            TagKey.codec(Registries.ITEM).optionalFieldOf("food").forGetter(Like::food),
            TagKey.codec(Registries.ITEM).optionalFieldOf("with").forGetter(Like::with)
    ).apply(instance, Like::new));

    public static Like flavor(Flavor flavor) {
        return new Like(Optional.of(flavor), Optional.empty(), Optional.empty());
    }

    public static Like food(TagKey<Item> tag) {
        return new Like(Optional.empty(), Optional.of(tag), Optional.empty());
    }

    public static Like with(TagKey<Item> tag) {
        return new Like(Optional.empty(), Optional.empty(), Optional.of(tag));
    }

    public boolean matches(ItemStack stack) {
        return flavor.filter(liked -> tastesOf(stack, liked)).isPresent()
                || food.filter(stack::is).isPresent()
                || with.filter(tag -> stack.is(tag) || contains(stack, tag)).isPresent();
    }

    private static boolean tastesOf(ItemStack stack, Flavor flavor) {
        Dish dish = stack.get(Foodways.DISH);
        if (dish == null && FoodIngredient.get(stack.getItem()) != null) {
            dish = new Dish(List.of(Dish.Ingredient.of(stack)));
        }
        return dish != null && dish.flavors().getOrDefault(flavor, 0) > 0;
    }

    private static boolean contains(ItemStack stack, TagKey<Item> tag) {
        Dish dish = stack.get(Foodways.DISH);
        return dish != null && dish.ingredients().stream().anyMatch(ingredient -> StewItem.is(ingredient, tag)
                || ingredient.mixedIn().stream().anyMatch(mixed -> StewItem.is(mixed, tag)));
    }

    /** Such as "salty food" or "fish". */
    public Component getName() {
        return flavor.map(liked -> Component.translatable("like.foodways.flavor." + liked.getSerializedName()))
                .orElseGet(() -> Component.translatable(Util.makeDescriptionId("like", food.or(() -> with).orElseThrow().location())));
    }
}
