package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The place an ingredient fills in a meal. */
public enum Part implements StringRepresentable {
    BASE,
    MAIN,
    SIDE,
    ACCENT,
    DRINK;

    public static final Codec<Part> CODEC = StringRepresentable.fromEnum(Part::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
