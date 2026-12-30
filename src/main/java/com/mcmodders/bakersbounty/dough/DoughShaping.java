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

    /**
     * What shaping the held stack would do.
     *
     * @param doughUsed      how many of the held items get shaped (1 for dough on a block), 0 if the shape isn't possible now
     * @param result         the shaped dough, one item of it
     * @param resultCount    how many come out
     * @param sticksPerDough sticks needed to shape any of it, or for all the dough on a block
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

    /** Plans shaping the whole stack, or as much of it as there are sticks for or as comes out even. */
    public static Plan plan(Player player, ItemStack stack, DoughShape shape, boolean big) {
        if (!(stack.getItem() instanceof DoughItem dough) || shape == DoughShape.BALL || big && shape != DoughShape.FLATBREAD) {
            return Plan.NONE;
        }

        ItemStack result = DoughTraits.of(stack).pressed().applyTo(new ItemStack(DoughItem.get(dough.getGrind(), shape, big)));
        if (dough.getShape() == shape && dough.isBig() == big || needsStarter(stack, shape)) {
            return new Plan(0, result, 0, 0, 0, 0);
        }

        // Counted in half balls, since both the held dough and the result can be big, or buns
        int perDough = dough.getHalves();
        int perResult = shape.getHalves(big);
        boolean freeSticks = player.hasInfiniteMaterials();
        int used = stack.getCount();
        int sticksPerDough = 0;
        if (shape == DoughShape.TWIST) {
            // Two buns make one twist
            sticksPerDough = Math.max(1, perDough / perResult);
            if (!freeSticks) {
                used = Math.min(used, player.getInventory().countItem(Items.STICK) * perResult / perDough);
            }
        }
        while (used * perDough % perResult != 0) {
            used--;
        }

        int count = used * perDough / perResult;
        int returned = dough.getShape() == DoughShape.TWIST && !freeSticks ? used : 0;
        return new Plan(used, result, count, sticksPerDough, sticksPerDough == 0 || freeSticks ? 0 : count, returned);
    }

    /**
     * Plans shaping the dough on a block. All of it gets shaped, so there must be sticks for all of it.
     * Balls are the way to carry it off and shape it later.
     */
    public static Plan plan(Player player, DoughBlockEntity dough, DoughShape shape, boolean big) {
        if (!dough.canShape() || big && shape != DoughShape.FLATBREAD) {
            return Plan.NONE;
        }

        ItemStack result = dough.getDough(shape, big);
        if (dough.getBalls() * 2 % shape.getHalves(big) != 0 || needsStarter(dough.getContents(), shape)) {
            return new Plan(0, result, 0, 0, 0, 0);
        }
        int sticks = shape == DoughShape.TWIST ? dough.getBalls() : 0;
        boolean freeSticks = player.hasInfiniteMaterials();
        boolean possible = freeSticks || player.getInventory().countItem(Items.STICK) >= sticks;
        return new Plan(possible ? 1 : 0, result, result.getCount(), sticks, freeSticks ? 0 : sticks, 0);
    }

    /** Whether this shape isn't possible because the dough doesn't rise. */
    public static boolean needsStarter(ItemStack dough, DoughShape shape) {
        return shape.isLoaf() && !Rise.hasStarter(dough);
    }

    public static void takeSticks(Player player, int count) {
        if (count > 0) {
            player.getInventory().clearOrCountMatchingItems(
                    item -> item.is(Items.STICK), count, player.inventoryMenu.getCraftSlots());
        }
    }

    /** Shapes the dough in this hand. Server side; does nothing if it isn't possible any more. */
    public static void shape(Player player, InteractionHand hand, DoughShape shape, boolean big) {
        ItemStack stack = player.getItemInHand(hand);
        Plan plan = plan(player, stack, shape, big);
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
