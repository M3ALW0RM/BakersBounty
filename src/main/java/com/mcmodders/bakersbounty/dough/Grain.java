package com.mcmodders.bakersbounty.dough;

import com.mcmodders.bakersbounty.registry.ModDataComponents;
import com.mcmodders.bakersbounty.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * The grains flour is made from. The grain decides how dough behaves: each makes one kind of bread better than any
 * other grain does, and none gives an effect. A blend is in between (see Blend).
 */
public enum Grain implements StringRepresentable {
    /** Stretchy and slow. It climbs tall, which makes it the one for loaves. */
    WHEAT(6, 4 * 60 * 20, 1, 0, 0, 1, 0xFFFFFFFF),
    /** Soft and sticky: soon smooth and soon risen, but it spreads more than it climbs. Its flatbread fills more. */
    EINKORN(3, 2 * 60 * 20, 0.65F, 1, 1, 1.25F, 0xFFFFE4A0),
    /** No grain, but flour all the same, for whoever has chestnuts from another mod. Nothing in it stretches, so it stays dense. It is sweet. */
    CHESTNUT(4, 5 * 60 * 20, 0.5F, 0.6F, 1, 1, 0xFFE2BE92);

    /** How much flour goes into one dough ball. */
    public static final int FLOUR_PER_BALL = 3;

    public static final Codec<Grain> CODEC = StringRepresentable.fromEnum(Grain::values);

    private final int kneads;
    private final int riseTicks;
    private final float lift;
    private final float softness;
    private final int flatbreadHunger;
    private final float flatbreadSaturation;
    private final int color;

    Grain(int kneads, int riseTicks, float lift, float softness, int flatbreadHunger, float flatbreadSaturation, int color) {
        this.kneads = kneads;
        this.riseTicks = riseTicks;
        this.lift = lift;
        this.softness = softness;
        this.flatbreadHunger = flatbreadHunger;
        this.flatbreadSaturation = flatbreadSaturation;
        this.color = color;
    }

    /** How many presses make the dough smooth. */
    public int getKneads() {
        return kneads;
    }

    /** How long dough takes to rise, away from a warm oven. */
    public int getRiseTicks() {
        return riseTicks;
    }

    /** Whether it has gluten, without which dough doesn't hold together (see {@link Blend#holdsTogether}). */
    public boolean hasGluten() {
        return this != CHESTNUT;
    }

    /** How high a loaf gets and how many slices that makes, where 1 is the tallest. */
    public float getLift() {
        return lift;
    }

    /** How much the dough sags and sticks, from 0 to 1. Only for how it looks and sounds. */
    public float getSoftness() {
        return softness;
    }

    /** Extra hunger for each ball of dough in flatbread or a twist. */
    public int getFlatbreadHunger() {
        return flatbreadHunger;
    }

    /** Multiplies the saturation of flatbread and twists. */
    public float getFlatbreadSaturation() {
        return flatbreadSaturation;
    }

    /** Laid over the textures of flour, dough and bread, as ARGB. */
    public int getColor() {
        return color;
    }

    public Item getFlour() {
        return (switch (this) {
            case WHEAT -> ModItems.WHEAT_FLOUR;
            case EINKORN -> ModItems.EINKORN_FLOUR;
            case CHESTNUT -> ModItems.CHESTNUT_FLOUR;
        }).get();
    }

    /** Chestnuts are only ground in a quern: they are too big for a stone in the hand. */
    public List<Grind> getGrinds() {
        return this == CHESTNUT ? List.of(Grind.COARSE) : List.of(Grind.values());
    }

    public ItemStack getFlour(Grind grind, int count) {
        return ground(new ItemStack(getFlour(), count), grind);
    }

    public ItemStack getSac(Grind grind) {
        return ground((switch (this) {
            case WHEAT -> ModItems.WHEAT_FLOUR_SAC;
            case EINKORN -> ModItems.EINKORN_FLOUR_SAC;
            case CHESTNUT -> ModItems.CHESTNUT_FLOUR_SAC;
        }).toStack(), grind);
    }

    private static ItemStack ground(ItemStack stack, Grind grind) {
        stack.set(ModDataComponents.GRIND.get(), grind);
        return stack;
    }

    public Component getName() {
        return Component.translatable("grain.bakersbounty." + key());
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return key();
    }
}
