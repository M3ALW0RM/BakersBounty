package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The place an ingredient fills in a meal. */
public enum Part implements StringRepresentable {
    /** Flour and the like. Each food mod measures what it bases its food on in its own way, and this is for other dishes. */
    BASE(5),
    MAIN(20),
    SIDE(20),
    ACCENT(5),
    DRINK(20);

    public static final Codec<Part> CODEC = StringRepresentable.fromEnum(Part::values);

    private final int portion;

    Part(int portion) {
        this.portion = portion;
    }

    /** Grams that one portion of food takes, or 0 if it isn't weighed. */
    public int getPortion() {
        return portion;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
