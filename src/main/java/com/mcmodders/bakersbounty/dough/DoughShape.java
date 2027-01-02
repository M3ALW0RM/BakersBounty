package com.mcmodders.bakersbounty.dough;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What a piece of dough has been shaped into. A ball is unshaped: it can be carried, but not baked yet. */
public enum DoughShape {
    BALL,
    FLATBREAD,
    TWIST,
    LOAF,
    LONG_LOAF,
    /** One of these is half a ball, so a loaf's worth of dough makes four. */
    BUN;

    /** How much dough one of these takes, in half balls. Only flatbread comes in big. */
    public int getHalves(boolean big) {
        return big ? 8 : switch (this) {
            case BALL, FLATBREAD, TWIST -> 2;
            case LOAF, LONG_LOAF -> 4;
            case BUN -> 1;
        };
    }

    /** Whether this is a loaf of some size: it has to rise, bakes only in an oven and can be scored. */
    public boolean isLoaf() {
        return this == LOAF || this == LONG_LOAF || this == BUN;
    }

    public Component getName() {
        return Component.translatable("dough_shape.bakersbounty." + name().toLowerCase(Locale.ROOT));
    }
}
