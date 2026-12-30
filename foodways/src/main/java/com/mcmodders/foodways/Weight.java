package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Ingredients are measured in grams. What is left of the last one goes back to the player chopped (see
 * {@link ChoppedItem}), so nothing is wasted.
 */
public final class Weight {

    /** Every weight is a multiple of this, which is one piece of chopped ingredient. */
    public static final int STEP = 5;

    public static final Codec<Integer> CODEC = Codec.intRange(0, 10_000).validate(grams -> grams % STEP == 0
            ? DataResult.success(grams) : DataResult.error(() -> "Weight has to be a multiple of " + STEP + ": " + grams));

    private Weight() {
    }

    /** Grams of one of these, or 0 if it isn't weighed. */
    public static int of(ItemStack stack) {
        Integer own = stack.get(Foodways.WEIGHT);
        if (own != null) {
            return own;
        }
        FoodIngredient ingredient = FoodIngredient.get(stack);
        return ingredient == null ? 0 : ingredient.weight();
    }

    public static Component describe(int grams) {
        return Component.translatable("weight.foodways", grams);
    }

    /** Grams of this that the player can use: what is held, and the chopped pieces of the same kind they carry. */
    public static int available(Player player, ItemStack held) {
        int grams = held.getCount() * of(held);
        for (ItemStack chopped : findChopped(player, held)) {
            grams += chopped.getCount() * of(chopped);
        }
        return grams;
    }

    /** What would be left over, chopped, after using this many grams. */
    public static int leftover(Player player, ItemStack held, int grams) {
        for (ItemStack chopped : findChopped(player, held)) {
            grams -= chopped.getCount() * of(chopped);
        }
        return player.hasInfiniteMaterials() || grams <= 0 ? 0 : Math.ceilDiv(grams, of(held)) * of(held) - grams;
    }

    /**
     * Uses up this many grams, chopped pieces first. What is left of the last whole one goes to the player. Check that
     * there is enough first.
     *
     * @return what was used, which comes to exactly this weight
     */
    public static List<ItemStack> take(Player player, ItemStack held, int grams) {
        List<ItemStack> used = new ArrayList<>();
        boolean free = player.hasInfiniteMaterials();
        int left = grams;
        if (!free) {
            for (ItemStack chopped : findChopped(player, held)) {
                int pieces = Math.min(chopped.getCount(), left / STEP);
                if (pieces > 0) {
                    used.add(chopped.split(pieces));
                    left -= pieces * STEP;
                }
            }
        }
        int weight = of(held);
        int whole = left / weight;
        int cut = left % weight;
        if (whole > 0) {
            used.add(held.copyWithCount(whole));
        }
        if (cut > 0) {
            used.add(ChoppedItem.of(held, cut));
        }
        if (!free) {
            ItemStack rest = cut > 0 ? ChoppedItem.of(held, weight - cut) : ItemStack.EMPTY;
            held.shrink(whole + (cut > 0 ? 1 : 0));
            if (!rest.isEmpty()) {
                player.getInventory().placeItemBackInInventory(rest);
            }
        }
        return used;
    }

    /** The chopped pieces of the same variety, apart from the held stack itself. */
    private static List<ItemStack> findChopped(Player player, ItemStack held) {
        ItemStack piece = ChoppedItem.of(held, STEP);
        Inventory inventory = player.getInventory();
        List<ItemStack> found = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != held && ItemStack.isSameItemSameComponents(stack, piece)) {
                found.add(stack);
            }
        }
        return found;
    }
}
