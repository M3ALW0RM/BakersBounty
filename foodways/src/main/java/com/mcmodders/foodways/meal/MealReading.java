package com.mcmodders.foodways.meal;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * What a meal does. The kind comes from what is on the table and the time from how much there is to share, never
 * from a flavor. The preview and the meal itself both use this.
 *
 * @param foods  how many different foods there are
 * @param eaters how many players eat them
 */
public record MealReading(MealKind kind, int foods, int eaters) {

    public static final int MINUTES_PER_FOOD = 2;
    public static final int MINUTES_PER_COMPANION = 1;
    public static final int MAX_FOODS = 5;
    public static final int MAX_COMPANIONS = 4;

    public static MealReading of(Collection<ItemStack> spread, int eaters) {
        Set<Object> different = new HashSet<>();
        boolean hot = false;
        for (ItemStack food : spread) {
            different.add(getSameness(food));
            hot |= isHot(food);
        }
        return new MealReading(hot ? MealKind.HOT_SUPPER : MealKind.COLD_MEAL, different.size(), eaters);
    }

    public static boolean isHot(ItemStack food) {
        return food.is(Foodways.HOT_FOODS);
    }

    public int minutes() {
        return foods == 0 ? 0 : MINUTES_PER_FOOD * Math.min(foods, MAX_FOODS)
                + MINUTES_PER_COMPANION * Math.clamp(eaters - 1, 0, MAX_COMPANIONS);
    }

    /** Equal for foods that count as the same. Breads differ by what is in them and how they were baked, not by shape or flour. */
    private static Object getSameness(ItemStack food) {
        Set<Item> additions = new HashSet<>();
        Dish dish = food.get(Foodways.DISH);
        if (dish != null) {
            for (Item item : dish.items()) {
                FoodIngredient ingredient = FoodIngredient.get(item);
                if (ingredient != null && ingredient.part() != Part.BASE) {
                    additions.add(item);
                }
            }
        }
        return new Sameness(food.is(Tags.Items.FOODS_BREAD) ? "bread" : food.getItem(), food.getOrDefault(Foodways.VARIETY, ""), additions);
    }

    private record Sameness(Object food, String variety, Set<Item> additions) {
    }
}
