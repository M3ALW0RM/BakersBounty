package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The five flavors. They are taste and nothing else: no flavor gives an effect. */
public enum Flavor implements StringRepresentable {
    SWEET(0xFF9CC8),
    SALTY(0x9CD3FF),
    SOUR(0xD9E650),
    SPICY(0xFF7A4D),
    BITTER(0xC79A72);

    public static final Codec<Flavor> CODEC = StringRepresentable.fromEnum(Flavor::values);

    private final int color;

    Flavor(int color) {
        this.color = color;
    }

    public int getColor() {
        return color;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The flavor's name and strength in its color, such as "Sweet ■■". */
    public MutableComponent describe(int dots) {
        return Component.translatable("flavor.foodways." + getSerializedName())
                .append(" " + "■".repeat(dots)).withColor(color);
    }
}
