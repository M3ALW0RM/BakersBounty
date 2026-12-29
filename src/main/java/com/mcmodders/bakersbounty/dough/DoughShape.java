package com.mcmodders.bakersbounty.dough;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What a piece of dough has been shaped into. A ball is unshaped: it can be carried, but not baked yet. */
public enum DoughShape {
    BALL,
    FLATBREAD,
    TWIST;

    public Component getName() {
        return Component.translatable("dough_shape.bakersbounty." + key());
    }

    private String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
