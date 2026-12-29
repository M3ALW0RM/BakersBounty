package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * What an item brings to a dish. With two flavors, the main one counts for two dots and the other for one.
 *
 * @param strength dots of the main flavor, when it is the only one
 * @param servings how many portions of food one item is enough for
 */
public record FoodIngredient(Part part, Optional<Flavor> flavor, Optional<Flavor> secondFlavor, int strength, int servings) {

    public static final Codec<FoodIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Part.CODEC.fieldOf("part").forGetter(FoodIngredient::part),
            Flavor.CODEC.optionalFieldOf("flavor").forGetter(FoodIngredient::flavor),
            Flavor.CODEC.optionalFieldOf("second_flavor").forGetter(FoodIngredient::secondFlavor),
            Codec.intRange(1, 2).optionalFieldOf("strength", 1).forGetter(FoodIngredient::strength),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("servings", 1).forGetter(FoodIngredient::servings)
    ).apply(instance, FoodIngredient::new));

    public static FoodIngredient plain(Part part, int servings) {
        return new FoodIngredient(part, Optional.empty(), Optional.empty(), 1, servings);
    }

    public static FoodIngredient of(Part part, Flavor flavor, int strength, int servings) {
        return new FoodIngredient(part, Optional.of(flavor), Optional.empty(), strength, servings);
    }

    public static FoodIngredient of(Part part, Flavor main, Flavor second, int servings) {
        return new FoodIngredient(part, Optional.of(main), Optional.of(second), 2, servings);
    }

    /** What this item brings, or null if it isn't an ingredient. */
    @Nullable
    @SuppressWarnings("deprecation")
    public static FoodIngredient get(Item item) {
        return item.builtInRegistryHolder().getData(Foodways.INGREDIENT);
    }

    public int dots() {
        return secondFlavor.isPresent() ? 2 : strength;
    }

    /** How many of the item this many portions take. */
    public int countFor(int portions) {
        return (portions + servings - 1) / servings;
    }

    /** Hunger one portion adds, rounded up so that cooking never costs food. */
    public int nutrition(Item item) {
        FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
        return food == null ? 0 : (food.nutrition() + servings - 1) / servings;
    }

    public float saturation(Item item) {
        FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
        return food == null ? 0 : food.saturation() / servings;
    }
}
