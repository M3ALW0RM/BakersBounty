package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.items.BreadItem;
import com.mcmodders.bakersbounty.items.FlourItem;
import com.mcmodders.bakersbounty.items.StarterItem;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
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
 * What sets one dough or bread apart from another of the same item: how it was kneaded, what is in it and how
 * far it has risen.
 * Whatever turns dough into something else has to pass these on.
 *
 * @param dish  the flour and everything added to it, or null if nothing was added
 * @param risen how far it has risen in percent, or null without starter (see Rise)
 */
public record DoughTraits(boolean rustic, @Nullable Dish dish, @Nullable Integer risen) {

    private static final int FULL = 20;

    public static DoughTraits of(ItemStack stack) {
        return new DoughTraits(Rustic.is(stack), stack.get(Foodways.DISH), stack.get(ModDataComponents.RISEN.get()));
    }

    /** How far it has risen, as in Rise. */
    public float getRisen() {
        return risen == null ? 0 : risen / 100F;
    }

    /** Shaping dough again presses the air out. */
    public DoughTraits pressed() {
        return risen == null ? this : new DoughTraits(rustic, dish, 0);
    }

    /** Gives this dough or bread these traits. Bread also gets the matching food values. */
    public ItemStack applyTo(ItemStack stack) {
        if (rustic) {
            stack.set(ModDataComponents.RUSTIC.get(), Unit.INSTANCE);
        }
        if (dish != null) {
            stack.set(Foodways.DISH, dish);
        }
        if (stack.getItem() instanceof BreadItem bread) {
            applyRise(stack, bread);
        } else if (risen != null) {
            stack.set(ModDataComponents.RISEN.get(), risen);
        }
        FoodProperties food = stack.getItem().components().get(DataComponents.FOOD);
        if (food != null && stack.getItem() instanceof BreadItem bread && (rustic || dish != null)) {
            stack.set(DataComponents.FOOD, adjust(food, bread.getBalls()));
        }
        return stack;
    }

    private void applyRise(ItemStack stack, BreadItem bread) {
        Rise rise = risen == null ? null : Rise.at(getRisen());
        if (rise == null || rise == Rise.DENSE && bread.getShape() != DoughShape.LOAF) {
            return;
        }
        stack.set(ModDataComponents.RISEN.get(), rise.getPercent());
        int slices = rise.getSlices(bread.getShape(), bread.isBig());
        if (slices > 0) {
            stack.set(Foodways.SLICES, slices);
        }
        if (rise == Rise.TANGY) {
            // Now the starter can be tasted
            Item starter = ModItems.STARTER.get();
            Dish plain = dish == null ? Dish.of(List.of(bread.getFlour().getItem())) : dish;
            stack.set(Foodways.DISH, plain.items().contains(starter) ? plain : plain.with(starter));
        }
        Bake.of(stack).applyTo(stack);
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

    /** What was added to the flour, other than starter. */
    public static List<Item> getAdditions(@Nullable Dish dish) {
        return dish == null ? List.of() : dish.items().stream().filter(item -> !(item instanceof FlourItem || item instanceof StarterItem)).toList();
    }

    /** The full name, such as "Rustic Small Gritty Honey and Apple Flatbread". */
    public static Component name(ItemStack stack, Component plainName) {
        List<Item> additions = getAdditions(stack.get(Foodways.DISH));
        Component name = additions.isEmpty() ? plainName
                : Component.translatable(stack.getDescriptionId() + ".with", DishText.list(additions));
        return Rise.describe(stack, Rustic.is(stack) ? Component.translatable("item.bakersbounty.rustic", name) : name);
    }
}
