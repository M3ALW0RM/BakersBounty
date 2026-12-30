package com.mcmodders.kithplants.chili;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** Which block of the plant this is. A plant with more than one section needs two. */
public enum ChiliPart implements StringRepresentable {
    /** All of a plant that has only one block. */
    SHORT,
    LOWER,
    UPPER;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
