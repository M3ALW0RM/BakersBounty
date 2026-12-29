package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * What sets one dough or bread apart from another of the same item: how it was kneaded and what is in it.
 * Whatever turns dough into something else has to pass these on.
 *
 * @param dish the flour and everything added to it, or null if nothing was added
 */
public record DoughTraits(boolean rustic, @Nullable Dish dish) {

    private static final int FULL = 20;

    public static DoughTraits of(ItemStack stack) {
        return new DoughTraits(Rustic.is(stack), stack.get(Foodways.DISH));
    }

    /** Gives this dough or bread these traits. Bread also gets the matching food values. */
    public ItemStack applyTo(ItemStack stack) {
        if (rustic) {
            stack.set(ModDataComponents.RUSTIC.get(), Unit.INSTANCE);
        }
        if (dish != null) {
            stack.set(Foodways.DISH, dish);
        }
        FoodProperties food = stack.getItem().components().get(DataComponents.FOOD);
        if (food != null && stack.getItem() instanceof BreadItem bread && (rustic || dish != null)) {
            stack.set(DataComponents.FOOD, adjust(food, bread.getBalls()));
        }
        return stack;
    }

    private FoodProperties adjust(FoodProperties food, int balls) {
        int nutrition = food.nutrition() + (rustic ? Rustic.EXTRA_HUNGER : 0) + (dish == null ? 0 : getAddedHunger(dish) * balls);
        float saturation = food.saturation() * (rustic ? Rustic.SATURATION : 1);
        for (Item item : getAdditions(dish)) {
            FoodIngredient ingredient = FoodIngredient.get(item);
            if (ingredient != null) {
                saturation += ingredient.saturation(item) * balls;
            }
        }
        return new FoodProperties(Math.min(nutrition, FULL), saturation, food.canAlwaysEat(),
                food.eatSeconds() * (rustic ? Rustic.EATING_TIME : 1), food.usingConvertsTo(), food.effects());
    }

    /** Hunger that one ball's worth of these adds to bread. */
    public static int getAddedHunger(Dish dish) {
        return getAdditions(dish).stream().mapToInt(item -> {
            FoodIngredient ingredient = FoodIngredient.get(item);
            return ingredient == null ? 0 : ingredient.nutrition(item);
        }).sum();
    }

    /** What was added to the flour. */
    public static List<Item> getAdditions(@Nullable Dish dish) {
        return dish == null ? List.of() : dish.items().stream().filter(item -> !(item instanceof FlourItem)).toList();
    }

    /** The full name, such as "Rustic Small Gritty Honey and Apple Flatbread". */
    public static Component name(ItemStack stack, Component plainName) {
        List<Item> additions = getAdditions(stack.get(Foodways.DISH));
        Component name = additions.isEmpty() ? plainName
                : Component.translatable(stack.getDescriptionId() + ".with", DishText.list(additions));
        return Rustic.is(stack) ? Component.translatable("item.bakersbounty.rustic", name) : name;
    }
}
