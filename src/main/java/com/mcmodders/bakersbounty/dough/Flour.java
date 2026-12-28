package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModItems;
import net.minecraft.world.item.Item;

import java.util.Locale;

/** The kinds of flour dough can be made from. */
public enum Flour {
    GRITTY,
    COARSE;

    /** How much flour goes into one dough ball. */
    public static final int PER_BALL = 3;

    public Item getItem() {
        return (this == GRITTY ? ModItems.GRITTY_WHEAT_FLOUR : ModItems.COARSE_WHEAT_FLOUR).get();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
