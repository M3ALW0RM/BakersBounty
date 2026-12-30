package com.mcmodders.foodways;

import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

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
        chopped.set(Foodways.CHOPPED_FROM, BuiltInRegistries.ITEM.getKey(ingredient.getItem()));
        chopped.set(Foodways.IN_DISH, ingredient.get(Foodways.IN_DISH));
        Strain strain = ingredient.get(Foodways.STRAIN);
        if (strain != null) {
            Component name = ingredient.get(DataComponents.CUSTOM_NAME);
            chopped.set(Foodways.STRAIN, name == null ? strain : strain.named(name.getString()));
        }
        return chopped;
    }

    /** What this was chopped from, or the item itself if it is whole. Air if the mod it came from is gone. */
    public static Item getWhole(ItemStack stack) {
        if (!(stack.getItem() instanceof ChoppedItem)) {
            return stack.getItem();
        }
        ResourceLocation id = stack.get(Foodways.CHOPPED_FROM);
        return Optional.ofNullable(id).flatMap(BuiltInRegistries.ITEM::getOptional).orElse(Items.AIR);
    }

    @Override
    public Component getName(ItemStack stack) {
        Item whole = getWhole(stack);
        if (whole == Items.AIR) {
            return super.getName(stack);
        }
        Strain strain = stack.get(Foodways.STRAIN);
        Component name = strain == null || strain.looks().name().isEmpty()
                ? DishText.nameInDish(whole) : Component.literal(strain.looks().name());
        boolean chopped = !whole.builtInRegistryHolder().is(Foodways.NOT_CHOPPED);
        return Component.translatable(chopped ? "item.foodways.chopped.of" : "item.foodways.leftover.of", name);
    }
}
