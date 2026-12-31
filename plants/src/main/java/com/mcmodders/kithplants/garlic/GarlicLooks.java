package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Looks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.Optional;

/**
 * What the numbers in {@link Looks} stand for on garlic: the size is that of its cloves, the form is how many of them
 * make a bulb, and the color is that of its skin. Add skins to the end, or existing varieties change.
 */
public final class GarlicLooks {

    /** Grams of one clove of each size. */
    private static final int[] WEIGHTS = {5, 10, 20};
    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    // Bigger cloves and more of them both take longer, so that neither is simply better
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    private static final int[] CLOVES = {4, 6, 8};
    private static final float[] FILLING_TIMES_BY_CLOVES = {1, 1.25F, 1.5F};

    // How much of the cloves it was bred for fill out: by how many steps the climate is off, and by how many share the block
    private static final float[] BY_CLIMATE = {1, 0.9F, 0.8F, 0.65F, 0.5F, 0.4F};
    /** Together they give more than one alone, but less for each clove that was planted. */
    private static final float[] BY_CROWD = {1, 0.75F, 0.6F};
    /** One to plant again and one to use, even from the worst. */
    private static final int FEWEST_CLOVES = 2;

    private static final int[] SKINS = {0xFFF4EEDF, 0xFFA06CB4, 0xFFE59A9C, 0xFFD6A44E};
    private static final String[] SKIN_NAMES = {"white", "purple", "pink", "golden"};
    /** Whatever the skin, garlic is pale inside. */
    private static final int FLESH = 0xF3E8C4;

    /** From the wild one, which is strong, to mild. */
    private static final int[] DOTS = {3, 2, 1};
    private static final String[] STRENGTH_NAMES = {"strong", "medium", "mild"};

    public static final Looks.Kinds KINDS = new Looks.Kinds(WEIGHTS.length, CLOVES.length, SKINS.length, DOTS.length);

    private GarlicLooks() {
    }

    public static int size(Looks looks) {
        return Math.min(looks.size(), WEIGHTS.length - 1);
    }

    private static int form(Looks looks) {
        return looks.form() % CLOVES.length;
    }

    private static int skin(Looks looks) {
        return looks.color() % SKINS.length;
    }

    private static int strength(Looks looks) {
        return Math.min(looks.taste(), DOTS.length - 1);
    }

    /** Grams of one clove. */
    public static int weight(Looks looks) {
        return WEIGHTS[size(looks)];
    }

    /** In a bulb that lacked nothing. */
    public static int bredCloves(Looks looks) {
        return CLOVES[form(looks)];
    }

    /**
     * How many cloves fill out.
     *
     * @param off   how many steps the climate is off from what the plant likes
     * @param crowd how many grew in the block, itself included
     */
    public static int cloves(Looks looks, int off, int crowd) {
        float share = BY_CLIMATE[Math.min(off, BY_CLIMATE.length - 1)] * BY_CROWD[Math.clamp(crowd, 1, BY_CROWD.length) - 1];
        return Math.max(FEWEST_CLOVES, Math.round(bredCloves(looks) * share));
    }

    /** How many times as long as the quickest it takes to fill its bulb. */
    static float fillingTime(Looks looks) {
        return FILLING_TIMES[size(looks)] * FILLING_TIMES_BY_CLOVES[form(looks)];
    }

    /** Mild garlic is a little sweet. */
    public static InDish inDish(Looks looks) {
        int dots = DOTS[strength(looks)];
        return new InDish(dots, dots == 1 ? Optional.of(Flavor.SWEET) : Optional.empty(), FLESH);
    }

    /** Opaque ARGB. */
    public static int skinColor(Looks looks) {
        return SKINS[skin(looks)];
    }

    /** Such as "Small cloves, up to 4 per bulb, white, strong". */
    static Component describe(Looks looks) {
        return Component.translatable("garlic.kithplants", name("size", SIZE_NAMES[size(looks)]), bredCloves(looks),
                name("skin", SKIN_NAMES[skin(looks)]), name("strength", STRENGTH_NAMES[strength(looks)])).withStyle(ChatFormatting.GRAY);
    }

    private static Component name(String trait, String value) {
        return Component.translatable("garlic.kithplants." + trait + "." + value);
    }
}
