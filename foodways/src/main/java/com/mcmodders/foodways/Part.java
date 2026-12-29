package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The place an ingredient fills in a meal. The more different parts a dish has, the longer its comforts last. */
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

    public Component getName() {
        return Component.translatable("part.foodways." + getSerializedName());
    }
}
