package com.mcmodders.foodways;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** An item that holds ingredients of several kinds, which are poured into a pot as one. */
public interface IngredientSack {

    /** All that is in it, as one ingredient whose count and weight come to the whole. Empty if nothing is. */
    ItemStack asIngredient(ItemStack sack);

    /** Takes out this many grams, or only copies them in creative mode. Check that there is enough first. */
    List<ItemStack> pour(Player player, ItemStack sack, int grams);

    /** What a player would cook with when holding this. */
    static ItemStack open(ItemStack held) {
        ItemStack inside = held.getItem() instanceof IngredientSack sack ? sack.asIngredient(held) : held;
        return inside.isEmpty() ? held : inside;
    }
}
