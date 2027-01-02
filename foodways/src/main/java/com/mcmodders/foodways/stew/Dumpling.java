package com.mcmodders.foodways.stew;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * An item that goes into a stew whole instead of by weight, and floats in it as dumplings once the stew is ready. Every
 * bowl gets one. Mods implement this on their dough.
 */
public interface Dumpling {

    /** How many dumplings one item makes. */
    int PER_ITEM = 3;
    /** Hunger that one adds to a bowl. */
    int FILLING = 2;

    /** Whether this one can go in. */
    boolean isDumpling(ItemStack stack);

    /** What the stew remembers of it: a color of its own, and what is mixed into it. */
    Dish.Ingredient getIngredient(ItemStack stack);

    /** What it is called among the ingredients, such as "Wheat Dumpling". In the name of a stew it is always the short one. */
    default Component getName(Dish.Ingredient ingredient) {
        return DishText.nameInDish((Item) this);
    }

    static boolean is(ItemStack stack) {
        return stack.getItem() instanceof Dumpling dumpling && dumpling.isDumpling(stack);
    }

    static boolean is(Dish.Ingredient ingredient) {
        return ingredient.item().filter(Dumpling.class::isInstance).isPresent();
    }

    /** How many items a pot with this many bowls takes. */
    static int getItemsFor(int bowls) {
        return Math.ceilDiv(bowls, PER_ITEM);
    }
}
