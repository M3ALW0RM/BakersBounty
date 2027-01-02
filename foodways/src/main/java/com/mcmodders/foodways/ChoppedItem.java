package com.mcmodders.foodways;

import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;


/**
 * What is left of an ingredient after a recipe took only some of it. One item for every ingredient of every mod. Each piece
 * weighs {@link Weight#STEP} grams, so pieces of the same variety simply stack.
 */
public class ChoppedItem extends Item {

    public ChoppedItem(Properties properties) {
        super(properties);
    }

    /** This many grams of the same variety as this, whether that is whole or chopped already. */
    public static ItemStack of(ItemStack ingredient, int grams) {
        if (ingredient.getItem() instanceof ChoppedItem) {
            return ingredient.copyWithCount(grams / Weight.STEP);
        }
        ItemStack chopped = new ItemStack(Foodways.CHOPPED.get(), grams / Weight.STEP);
        chopped.set(Foodways.CHOPPED_FROM, BuiltInRegistries.ITEM.getKey(getWhole(ingredient)));
        chopped.set(Foodways.IN_DISH, ingredient.get(Foodways.IN_DISH));
        chopped.set(Foodways.STRAIN, Strain.of(ingredient));
        return chopped;
    }

    /**
     * What this was chopped from, or the item itself if it is whole. Air if the mod it came from is gone. Other items can
     * have the component too, such as half a fruit, and count as the whole one in a dish.
     */
    public static Item getWhole(ItemStack stack) {
        ResourceLocation id = stack.get(Foodways.CHOPPED_FROM);
        if (id == null) {
            return stack.getItem() instanceof ChoppedItem ? Items.AIR : stack.getItem();
        }
        return BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
    }

    @Override
    public Component getName(ItemStack stack) {
        Item whole = getWhole(stack);
        if (whole == Items.AIR) {
            return super.getName(stack);
        }
        Strain strain = stack.get(Foodways.STRAIN);
        Component name = strain == null || strain.looks().name().isEmpty()
                ? DishText.nameInDish(Dish.Ingredient.of(stack)) : Component.literal(strain.looks().name());
        boolean chopped = !whole.builtInRegistryHolder().is(Foodways.NOT_CHOPPED);
        return Component.translatable(chopped ? "item.foodways.chopped.of" : "item.foodways.leftover.of", name);
    }
}
