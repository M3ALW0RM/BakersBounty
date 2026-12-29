package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Rustic bread comes from dough that was kneaded only a little. It isn't worse, just different: it is more
 * filling, but takes twice as long to eat.
 */
public final class Rustic {

    static final int EXTRA_HUNGER = 2;
    static final int EXTRA_HUNGER_BUN = 1;
    // Matters most for big bread, which already fills the whole hunger bar
    static final float SATURATION = 1.25F;
    static final float EATING_TIME = 2;

    private Rustic() {
    }

    public static boolean is(ItemStack stack) {
        return stack.has(ModDataComponents.RUSTIC.get());
    }
}
