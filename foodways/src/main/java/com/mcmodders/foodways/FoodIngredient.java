package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * What an item brings to a dish. With two flavors, the main one counts for two dots and the other for one.
 *
 * @param strength dots of the main flavor, when it is the only one
 * @param weight   grams of one item, or 0 if it isn't weighed. How much a dish takes is up to the {@link Part}
 */
public record FoodIngredient(Part part, Optional<Flavor> flavor, Optional<Flavor> secondFlavor, int strength, int weight) {

    public static final Codec<FoodIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Part.CODEC.fieldOf("part").forGetter(FoodIngredient::part),
            Flavor.CODEC.optionalFieldOf("flavor").forGetter(FoodIngredient::flavor),
            Flavor.CODEC.optionalFieldOf("second_flavor").forGetter(FoodIngredient::secondFlavor),
            Codec.intRange(1, 2).optionalFieldOf("strength", 1).forGetter(FoodIngredient::strength),
            Weight.CODEC.optionalFieldOf("weight").forGetter(ingredient -> Optional.of(ingredient.weight))
    ).apply(instance, (part, flavor, second, strength, weight) ->
            new FoodIngredient(part, flavor, second, strength, weight.orElse(part.getPortion()))));

    public static FoodIngredient plain(Part part, int weight) {
        return new FoodIngredient(part, Optional.empty(), Optional.empty(), 1, weight);
    }

    public static FoodIngredient of(Part part, Flavor flavor, int strength, int weight) {
        return new FoodIngredient(part, Optional.of(flavor), Optional.empty(), strength, weight);
    }

    public static FoodIngredient of(Part part, Flavor main, Flavor second, int weight) {
        return new FoodIngredient(part, Optional.of(main), Optional.of(second), 2, weight);
    }

    /** What this item brings, or null if it isn't an ingredient. */
    @Nullable
    @SuppressWarnings("deprecation")
    public static FoodIngredient get(Item item) {
        return item.builtInRegistryHolder().getData(Foodways.INGREDIENT);
    }

    /** Also for what is left of an ingredient, chopped. */
    @Nullable
    public static FoodIngredient get(ItemStack stack) {
        return get(ChoppedItem.getWhole(stack));
    }

    public int dots() {
        return secondFlavor.isPresent() ? 2 : strength;
    }

    /** How many grams this many portions take. */
    public int gramsFor(int portions) {
        return part.getPortion() * portions;
    }

    /** How many portions of food one item is enough for. */
    private float getServings() {
        return weight == 0 ? 1 : (float) weight / part.getPortion();
    }

    /** Hunger one portion adds, rounded up so that cooking never costs food. */
    public int nutrition(Item item) {
        FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
        return food == null ? 0 : Mth.ceil(food.nutrition() / getServings());
    }

    public float saturation(Item item) {
        FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
        return food == null ? 0 : food.saturation() / getServings();
    }
}
