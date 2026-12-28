package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * Rustic bread comes from dough that was kneaded only a little. It isn't worse, just different: it keeps the
 * player full for longer, but takes longer to chew.
 */
public final class Rustic {

    private static final float SATURATION = 1.25F;
    private static final float EATING_TIME = 1.5F;

    private Rustic() {
    }

    public static boolean is(ItemStack stack) {
        return stack.has(ModDataComponents.RUSTIC.get());
    }

    /** Marks this dough or bread as rustic. Bread also gets the matching food values. */
    public static ItemStack make(ItemStack stack) {
        stack.set(ModDataComponents.RUSTIC.get(), Unit.INSTANCE);
        FoodProperties food = stack.getItem().components().get(DataComponents.FOOD);
        if (food != null) {
            stack.set(DataComponents.FOOD, new FoodProperties(food.nutrition(), food.saturation() * SATURATION,
                    food.canAlwaysEat(), food.eatSeconds() * EATING_TIME, food.usingConvertsTo(), food.effects()));
        }
        return stack;
    }

    public static Component name(ItemStack stack, Component name) {
        return is(stack) ? Component.translatable("item.bakersbounty.rustic", name) : name;
    }
}
