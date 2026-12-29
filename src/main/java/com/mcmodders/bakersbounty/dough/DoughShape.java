package com.mcmodders.bakersbounty.dough;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What a piece of dough has been shaped into. A ball is unshaped: it can be carried, but not baked yet. */
public enum DoughShape {
    BALL,
    FLATBREAD,
    TWIST,
    LOAF;

    private static final int BALLS_PER_BIG_FLATBREAD = 4;
    private static final int BALLS_PER_LOAF = 2;

    /** How many balls of dough one of these takes. Only flatbread comes in big. */
    public int getBalls(boolean big) {
        return big ? BALLS_PER_BIG_FLATBREAD : this == LOAF ? BALLS_PER_LOAF : 1;
    }

    public Component getName() {
        return Component.translatable("dough_shape.bakersbounty." + key());
    }

    /** Where this shape bakes, such as "Bakes in a stone oven". Not for a ball. */
    public Component getBakingPlace() {
        return Component.translatable("tooltip.bakersbounty.dough.bake." + key());
    }

    /** The same for dough that is on a block or about to be, where it rises if there is starter in it. */
    public Component getBakingPlace(boolean starter) {
        return starter ? Component.translatable("tooltip.bakersbounty.dough.rises", getBakingPlace()) : getBakingPlace();
    }

    private String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
