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
 * What sets one dough or bread apart from another of the same item: its grains, how it was kneaded, what is
 * in it, how far it has risen and what is cut into it.
 * Whatever turns dough into something else has to pass these on.
 *
 * @param blend the grains of its flour
 * @param dish  the flour and everything added to it, or null if nothing was added
 * @param risen how far it has risen in percent, or null without starter (see Rise)
 * @param scoring the pattern cut into it, or null
 */
public record DoughTraits(Blend blend, boolean rustic, @Nullable Dish dish, @Nullable Integer risen,
                          @Nullable Scoring scoring) {

    private static final int FULL = 20;

    /** Without a pattern in it. */
    public DoughTraits(Blend blend, boolean rustic, @Nullable Dish dish, @Nullable Integer risen) {
        this(blend, rustic, dish, risen, null);
    }

    public static DoughTraits of(ItemStack stack) {
        return new DoughTraits(Blend.of(stack), Rustic.is(stack), stack.get(Foodways.DISH), stack.get(ModDataComponents.RISEN.get()), Scoring.of(stack));
    }

    /** How far it has risen, as in Rise. */
    public float getRisen() {
        return risen == null ? 0 : risen / 100F;
    }

    /** The same, but of this flour. */
    public DoughTraits with(Blend blend) {
        return new DoughTraits(blend, rustic, dish, risen, scoring);
    }

    /** Shaping dough again presses the air out, and the cuts closed. */
    public DoughTraits pressed() {
        return new DoughTraits(blend, rustic, dish, risen == null ? null : 0);
    }

    /** Gives this dough or bread these traits. Bread also gets the matching food values. */
    public ItemStack applyTo(ItemStack stack) {
        blend.applyTo(stack);
        if (rustic) {
            stack.set(ModDataComponents.RUSTIC.get(), Unit.INSTANCE);
        }
        if (dish != null) {
            stack.set(Foodways.DISH, dish);
        }
        if (scoring != null) {
            stack.set(ModDataComponents.SCORING.get(), scoring);
        }
        if (stack.getItem() instanceof BreadItem bread) {
            applyRise(stack, bread);
        } else if (risen != null) {
            stack.set(ModDataComponents.RISEN.get(), risen);
        }
        FoodProperties food = stack.getItem().components().get(DataComponents.FOOD);
        if (food != null && stack.getItem() instanceof BreadItem bread && (rustic || dish != null || !blend.equals(Blend.WHEAT))) {
            stack.set(DataComponents.FOOD, adjust(food, bread));
        }
        return stack;
    }

    private void applyRise(ItemStack stack, BreadItem bread) {
        Rise rise = risen == null ? null : Rise.at(getRisen());
        if (rise == null || rise == Rise.DENSE && !bread.getShape().isLoaf()) {
            return;
        }
        stack.set(ModDataComponents.RISEN.get(), rise.getPercent());
        int slices = rise.getSlices(bread.getShape(), bread.isBig(), blend.getLift());
        if (slices > 0) {
            stack.set(Foodways.SLICES, slices);
        }
        if (rise == Rise.TANGY) {
            // Now the starter can be tasted
            Item starter = ModItems.STARTER.get();
            Dish plain = dish == null ? Dish.of(blend.getFlours()) : dish;
            stack.set(Foodways.DISH, plain.items().contains(starter) ? plain : plain.with(starter));
        }
        Bake.of(stack).applyTo(stack);
    }

    private FoodProperties adjust(FoodProperties food, BreadItem bread) {
        float balls = bread.getHalves() / 2F;
        boolean flat = !bread.getShape().isLoaf();
        float added = dish == null ? 0 : getAddedHunger(dish) * balls;
        int nutrition = food.nutrition() + (int) added
                + (!rustic ? 0 : bread.getShape() == DoughShape.BUN ? Rustic.EXTRA_HUNGER_BUN : Rustic.EXTRA_HUNGER)
                + (flat ? (int) (blend.average(Grain::getFlatbreadHunger) * balls) : 0);
        float saturation = food.saturation() * (rustic ? Rustic.SATURATION : 1)
                * (flat ? blend.average(Grain::getFlatbreadSaturation) : 1);
        // Hunger comes in whole points, so half a point in a bun is saturation instead
        saturation += added - (int) added;
        for (Item item : getAddedItems(dish)) {
            FoodIngredient ingredient = FoodIngredient.get(item);
            if (ingredient != null) {
                saturation += ingredient.saturation(item) * balls;
            }
        }
        return new FoodProperties(Math.min(nutrition, FULL), saturation, food.canAlwaysEat(),
                food.eatSeconds() * (rustic ? Rustic.EATING_TIME : 1), food.usingConvertsTo(), food.effects());
    }

    /** Hunger that one ball's worth of these adds to bread. */
    private static int getAddedHunger(Dish dish) {
        return getAddedItems(dish).stream().mapToInt(item -> {
            FoodIngredient ingredient = FoodIngredient.get(item);
            return ingredient == null ? 0 : ingredient.nutrition(item);
        }).sum();
    }

    /** What was added to the flour, other than starter. */
    public static List<Dish.Ingredient> getAdditions(@Nullable Dish dish) {
        return dish == null ? List.of() : dish.ingredients().stream().filter(ingredient -> ingredient.item()
                .filter(item -> !(item instanceof FlourItem || item instanceof StarterItem)).isPresent()).toList();
    }

    public static List<Item> getAddedItems(@Nullable Dish dish) {
        return getAdditions(dish).stream().flatMap(ingredient -> ingredient.item().stream()).toList();
    }

    /** What flour it is made of, such as "Gritty flour | Wheat 3/4, Einkorn 1/4". */
    public static Component describeFlour(Grind grind, Blend blend) {
        return Component.translatable("tooltip.bakersbounty.made_of", grind.getName(), blend.describe());
    }

    /** The full name, such as "Rustic Small Einkorn Flatbread with Honey and Apple". */
    public static Component name(ItemStack stack) {
        List<Dish.Ingredient> additions = getAdditions(stack.get(Foodways.DISH));
        Component name = Component.translatable(stack.getDescriptionId() + ".of", Blend.of(stack).getName());
        if (!additions.isEmpty()) {
            name = Component.translatable("item.bakersbounty.with", name, DishText.list(additions));
        }
        return Rise.describe(stack, Rustic.is(stack) ? Component.translatable("item.bakersbounty.rustic", name) : name);
    }
}
