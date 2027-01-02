package com.mcmodders.foodways.stew;

import com.mcmodders.foodways.Dish;
import com.mcmodders.foodways.DishText;
import com.mcmodders.foodways.FoodIngredient;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.Part;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** A bowl of stew, or of soup if the broth is thin. Everything about it follows from the {@link Dish} in it, and like any food it only feeds. */
public class StewItem extends Item {

    public static final FoodProperties PLAIN = new FoodProperties.Builder().nutrition(1).saturationModifier(0.6F).build();
    /** With less than this in the broth it is a soup. */
    public static final int MIN_STEW_INGREDIENTS = 4;
    private static final String SOUP = "soup";
    private static final int FULL = 20;
    /** Saturation for each point of hunger, for what can't be eaten outside a stew. As in Minecraft's own stews. */
    private static final float SATURATION = 1.2F;

    public StewItem(Properties properties) {
        super(properties);
    }

    /** One bowl with a portion of each of these. An ingredient that is in there twice is two portions. */
    public static ItemStack of(Level level, Dish dish) {
        ItemStack stew = new ItemStack(Foodways.STEW.get());
        stew.set(Foodways.DISH, dish);
        stew.set(DataComponents.FOOD, getFood(level, dish));
        if (isSoup(dish)) {
            // A meal counts soup and stew as different foods, even of the same ingredients
            stew.set(Foodways.VARIETY, SOUP);
        }
        return stew;
    }

    /** A stew has a lot in its broth, and something that thickens it. Anything else is a soup. */
    public static boolean isSoup(Dish dish) {
        return dish.ingredients().size() < MIN_STEW_INGREDIENTS || lacksThickener(dish);
    }

    /** Whether there is enough in it for a stew, but nothing that thickens it. */
    public static boolean lacksThickener(Dish dish) {
        return dish.ingredients().size() >= MIN_STEW_INGREDIENTS && dish.ingredients().stream().noneMatch(ingredient -> is(ingredient, Foodways.THICKENERS));
    }

    public static boolean is(Dish.Ingredient ingredient, TagKey<Item> tag) {
        return ingredient.item().map(ItemStack::new).filter(stack -> stack.is(tag)).isPresent();
    }

    private static FoodProperties getFood(Level level, Dish dish) {
        int nutrition = 0;
        float saturation = 0;
        for (Item item : dish.items()) {
            if (item instanceof Dumpling) {
                nutrition += Dumpling.FILLING;
                saturation += Dumpling.FILLING * SATURATION;
                continue;
            }
            FoodIngredient kind = FoodIngredient.get(item);
            if (kind == null) {
                continue;
            }
            Item cooked = getCooked(level, item);
            if (cooked.components().has(DataComponents.FOOD)) {
                nutrition += kind.nutrition(cooked);
                saturation += kind.saturation(cooked);
            } else {
                // Mushrooms, eggs and the like are no food on their own, but they are in a stew
                int filling = kind.part() == Part.MAIN ? 2 : kind.part() == Part.SIDE || kind.part() == Part.BASE ? 1 : 0;
                nutrition += filling;
                saturation += filling * SATURATION;
            }
        }
        return new FoodProperties(Math.clamp(nutrition, 1, FULL), saturation, false, PLAIN.eatSeconds(), Optional.empty(), List.of());
    }

    /** What a campfire would make of this, such as steak of raw beef, or the item itself if nothing. */
    public static Item getCooked(Level level, Item item) {
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(new ItemStack(item)), level)
                .map(recipe -> recipe.value().getResultItem(level.registryAccess()).getItem())
                .orElse(item);
    }

    @Override
    public Component getName(ItemStack stack) {
        Dish dish = stack.get(Foodways.DISH);
        return dish == null || dish.items().isEmpty() ? super.getName(stack) : getName(dish);
    }

    /**
     * Named after the two things there is most of, such as "Beef and Potato Stew". Dumplings are always one of the two, as
     * in "Chicken and Dumpling Stew". Accents and flour only count when there is nothing else.
     */
    public static Component getName(Dish dish) {
        List<Dish.Ingredient> there = dish.ingredients().stream().filter(ingredient -> ingredient.item().isPresent()).toList();
        List<Dish.Ingredient> dumplings = there.stream().filter(Dumpling::is).limit(1).toList();
        List<Dish.Ingredient> others = there.stream().filter(ingredient -> !Dumpling.is(ingredient)).toList();
        List<Dish.Ingredient> named = others.stream().filter(ingredient -> !isMinor(ingredient)).toList();
        // By name, so that two varieties of carrot are all carrot, but chickpeas and lentils aren't the same
        Map<Component, List<Dish.Ingredient>> portions = new LinkedHashMap<>();
        (named.isEmpty() && dumplings.isEmpty() ? others : named).forEach(ingredient ->
                portions.computeIfAbsent(DishText.nameInDish(ingredient), name -> new ArrayList<>()).add(ingredient));
        // The sort is stable, so on a tie the one that went in first counts
        List<Dish.Ingredient> most = Stream.concat(portions.values().stream()
                .sorted(Comparator.comparing(List::size, Comparator.reverseOrder())).limit(2 - dumplings.size()).map(List::getFirst), dumplings.stream()).toList();
        return Component.translatable(isSoup(dish) ? "item.foodways.stew.soup_of" : "item.foodways.stew.of", DishText.list(most));
    }

    private static boolean isMinor(Dish.Ingredient ingredient) {
        FoodIngredient kind = ingredient.item().map(FoodIngredient::get).orElse(null);
        return kind != null && (kind.part() == Part.ACCENT || kind.part() == Part.BASE);
    }

    // Not in the food component, because two bowls of the same stew would then never be equal
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        ItemStack left = super.finishUsingItem(stack, level, eater);
        if (eater instanceof Player player && player.hasInfiniteMaterials()) {
            return left;
        }
        ItemStack bowl = new ItemStack(Items.BOWL);
        if (left.isEmpty()) {
            return bowl;
        }
        if (!level.isClientSide && eater instanceof Player player) {
            player.getInventory().placeItemBackInInventory(bowl);
        }
        return left;
    }

    /** The same ingredient as it looks when cooked. One with a color of its own keeps that. */
    public static Dish.Ingredient cook(Level level, Dish.Ingredient ingredient) {
        return ingredient.inDish().isPresent() ? ingredient : ingredient.item()
                .map(item -> new Dish.Ingredient(BuiltInRegistries.ITEM.getKey(getCooked(level, item)))).orElse(ingredient);
    }
}
