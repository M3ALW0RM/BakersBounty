package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.breeding.Looks;
import net.minecraft.util.FastColor;

/**
 * How a chili looks. Its color shows how well the plant suits the place, from green to deep red. Its size and form are
 * bred, and are what the numbers in {@link Looks} stand for. Add forms to the end, or existing varieties change.
 */
public final class ChiliLooks {

    /** How big a grown chili is for each size. */
    static final float[] SIZES = {0.65F, 0.95F, 1.3F};
    /** Each has a model of a chili on the plant and an icon. */
    public static final String[] FORMS = {"long", "round", "horn"};

    // By how many steps the climate is off
    private static final int[] RIPE_COLORS = {0xFFB80F12, 0xFFD9381E, 0xFFE8732A, 0xFFE2A93A, 0xFFB5B53C, 0xFF7FAE3E};
    private static final int UNRIPE = 0xFF5E9C35;

    private ChiliLooks() {
    }

    public static int size(Looks looks) {
        return Math.min(looks.size(), SIZES.length - 1);
    }

    public static int form(Looks looks) {
        return looks.form() % FORMS.length;
    }

    /** How big it is on the plant, from a bud to grown. */
    public static float scale(Looks looks, int age) {
        return switch (age) {
            case ChiliBlock.BUDDING -> 1;
            case ChiliBlock.BUDDING + 1 -> 0.45F * SIZES[size(looks)];
            case ChiliBlock.BUDDING + 2 -> 0.75F * SIZES[size(looks)];
            default -> SIZES[size(looks)];
        };
    }

    /** What a ripe one looks like. From a plant that is out of place, that isn't red. */
    public static int color(int off) {
        return RIPE_COLORS[Math.min(off, ChiliShape.WORST)];
    }

    /** Turns from green by way of yellow. */
    public static int color(int off, int age) {
        return age == ChiliBlock.RIPE ? color(off)
                : age == ChiliBlock.RIPE - 1 ? FastColor.ARGB32.lerp(0.5F, UNRIPE, color(off + 3)) : UNRIPE;
    }

    /** The part with the leaves of one section: the better the climate, the fuller it is. */
    public static String leaves(int off) {
        return off <= 1 ? "leaves_full" : off <= 3 ? "leaves" : "leaves_sparse";
    }
}
