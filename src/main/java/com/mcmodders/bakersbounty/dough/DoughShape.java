package com.mcmodders.bakersbounty.dough;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What a piece of dough has been shaped into. A ball is unshaped and can't be baked yet. */
public enum DoughShape {
    BALL,
    FLATBREAD,
    TWIST;

    public Component getName() {
        return Component.translatable("dough_shape.bakersbounty." + key());
    }

    /** One line on what the finished bread is good for. */
    public Component getDescription() {
        return Component.translatable("dough_shape.bakersbounty." + key() + ".desc");
    }

    private String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
