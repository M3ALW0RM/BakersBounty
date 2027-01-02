package com.mcmodders.foodways;

import net.minecraft.world.item.ItemStack;

/** An item that goes into an oven whole and is roasted there, one by one or by the handful. Mods with an oven take these, whichever mod they are from. */
public interface Roastable {

    /** What it turns into, or empty if this one doesn't roast, such as one that already is. */
    ItemStack getRoasted(ItemStack stack);

    /** How many of them roast in a pile where one loaf would lie. */
    default int getPileSize() {
        return 1;
    }

    static boolean is(ItemStack stack) {
        return !roast(stack).isEmpty();
    }

    /** What any item turns into, or empty. */
    static ItemStack roast(ItemStack stack) {
        return stack.getItem() instanceof Roastable roastable ? roastable.getRoasted(stack) : ItemStack.EMPTY;
    }
}
