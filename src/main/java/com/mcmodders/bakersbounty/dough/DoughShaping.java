package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The rules for shaping dough by hand. The wheel uses them to preview, and the server to do the work. */
public final class DoughShaping {

    public static final int TWISTS_PER_BIG_DOUGH = 4;

    /**
     * What shaping the held stack would do.
     *
     * @param doughUsed      how many of the held items get shaped (1 for dough on a block), 0 if the shape isn't possible now
     * @param result         the shaped dough, one item of it
     * @param resultCount    how many come out
     * @param sticksPerDough sticks needed for each held item, or for all the dough on a block
     * @param sticksUsed     sticks taken from the inventory
     * @param sticksReturned sticks given back when a twist is reshaped
     */
    public record Plan(int doughUsed, ItemStack result, int resultCount, int sticksPerDough, int sticksUsed, int sticksReturned) {
        public static final Plan NONE = new Plan(0, ItemStack.EMPTY, 0, 0, 0, 0);

        public boolean isPossible() {
            return doughUsed > 0;
        }
    }

    private DoughShaping() {
    }

    /** Plans shaping the whole stack, or as much of it as there are sticks for. */
    public static Plan plan(Player player, ItemStack stack, DoughShape shape) {
        if (!(stack.getItem() instanceof DoughItem dough) || shape == DoughShape.BALL) {
            return Plan.NONE;
        }

        boolean twist = shape == DoughShape.TWIST;
        ItemStack result = new ItemStack(DoughItem.get(dough.getFlour(), shape, dough.isBig() && !twist));
        if (Rustic.is(stack)) {
            Rustic.make(result);
        }
        if (dough.getShape() == shape) {
            return new Plan(0, result, 0, 0, 0, 0);
        }

        boolean freeSticks = player.hasInfiniteMaterials();
        int count = stack.getCount();
        if (twist) {
            int perDough = dough.isBig() ? TWISTS_PER_BIG_DOUGH : 1;
            int used = freeSticks ? count : Math.min(count, player.getInventory().countItem(Items.STICK) / perDough);
            return new Plan(used, result, used * perDough, perDough, freeSticks ? 0 : used * perDough, 0);
        }
        int returned = dough.getShape() == DoughShape.TWIST && !freeSticks ? count : 0;
        return new Plan(count, result, count, 0, 0, returned);
    }

    /** Plans shaping the dough on a block. All of it gets shaped, so there must be sticks for all of it. */
    public static Plan plan(Player player, DoughBlockEntity dough, DoughShape shape, boolean big) {
        if (!dough.canShape() || shape == DoughShape.BALL
                || big && (shape != DoughShape.FLATBREAD || dough.getBalls() < DoughBlockEntity.MAX_BALLS)) {
            return Plan.NONE;
        }

        ItemStack result = dough.getDough(shape, big);
        int sticks = shape == DoughShape.TWIST ? dough.getBalls() : 0;
        boolean freeSticks = player.hasInfiniteMaterials();
        boolean possible = freeSticks || player.getInventory().countItem(Items.STICK) >= sticks;
        return new Plan(possible ? 1 : 0, result, result.getCount(), sticks, freeSticks ? 0 : sticks, 0);
    }

    public static void takeSticks(Player player, int count) {
        if (count > 0) {
            player.getInventory().clearOrCountMatchingItems(
                    item -> item.is(Items.STICK), count, player.inventoryMenu.getCraftSlots());
        }
    }

    /** Shapes the dough in this hand. Server side; does nothing if it isn't possible any more. */
    public static void shape(Player player, InteractionHand hand, DoughShape shape) {
        ItemStack stack = player.getItemInHand(hand);
        Plan plan = plan(player, stack, shape);
        if (!plan.isPossible()) {
            return;
        }

        takeSticks(player, plan.sticksUsed());
        stack.shrink(plan.doughUsed());

        int left = plan.resultCount();
        if (stack.isEmpty()) {
            int inHand = Math.min(left, plan.result().getMaxStackSize());
            player.setItemInHand(hand, plan.result().copyWithCount(inHand));
            left -= inHand;
        }
        give(player, plan.result(), left);
        give(player, new ItemStack(Items.STICK), plan.sticksReturned());

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.5F, 0.8F);
    }

    private static void give(Player player, ItemStack item, int count) {
        while (count > 0) {
            int size = Math.min(count, item.getMaxStackSize());
            player.getInventory().placeItemBackInInventory(item.copyWithCount(size));
            count -= size;
        }
    }
}
