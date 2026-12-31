package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Looks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.Optional;

/**
 * What the numbers in {@link Looks} stand for on a chili. Its color is a gradient from green, and how far along it a
 * chili gets shows how well the plant suits the place. Add forms and colors to the end, or existing varieties change.
 */
public final class ChiliLooks {

    /** How big a grown chili is for each size. */
    static final float[] SIZES = {0.65F, 0.95F, 1.3F};
    /** Grams of one chili of each size. */
    private static final int[] WEIGHTS = {10, 20, 40};
    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    /** A smaller chili is hotter than its strain, and a bigger one milder. */
    private static final int[] HEAT_BY_SIZE = {1, 0, -1};
    /** Each has a model of a chili on the plant and an icon. */
    public static final String[] FORMS = {"long", "round", "horn"};

    /** From the wild one, which is hot, to mild. */
    private static final int[] HEAT = {3, 2, 1};
    /** What it tastes like, by its dots. */
    private static final String[] HEAT_NAMES = {"none", "mild", "medium", "hot", "fiery"};

    private static final String[] COLOR_NAMES = {"red", "gold", "purple", "black", "cream"};
    // For each color, by how many steps the climate is off. None passes through the end of another, so that a red one
    // that struggles isn't taken for a golden one
    private static final int[][] GRADIENTS = {
            {0xFFB80F12, 0xFFC92F1C, 0xFFB0522A, 0xFF9C7434, 0xFF8F9A3A, 0xFF7FAE3E},
            {0xFFF5B81C, 0xFFE3BC30, 0xFFCDBB3C, 0xFFB5B742, 0xFF9BB341, 0xFF7FAE3E},
            {0xFF7A22A0, 0xFF83409C, 0xFF85598C, 0xFF83706E, 0xFF819050, 0xFF7FAE3E},
            {0xFF332838, 0xFF3C3638, 0xFF464A36, 0xFF556636, 0xFF698A3A, 0xFF7FAE3E},
            {0xFFF6EBC4, 0xFFE6E3AE, 0xFFD2DA94, 0xFFBACF7A, 0xFF9CC05A, 0xFF7FAE3E}
    };

    /** For each color, what a chili looks like just before it ripens. The same everywhere, as it is picked like that. */
    private static final int[] GREENS = {0xFF3F8F2F, 0xFFA3C83A, 0xFF677A50, 0xFF29421F, 0xFFBFDB93};

    public static final Looks.Kinds KINDS = new Looks.Kinds(SIZES.length, FORMS.length, GRADIENTS.length, HEAT.length, 1);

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

    /** Grams of one chili. */
    public static int weight(Looks looks) {
        return WEIGHTS[size(looks)];
    }

    /** How many times as long as the smallest it takes from bud to ripe. */
    static float fillingTime(Looks looks) {
        return FILLING_TIMES[size(looks)];
    }

    /** A green one is a step milder than it would have been. */
    private static int heat(Looks looks, boolean green) {
        return Math.clamp(HEAT[Math.min(looks.taste(), HEAT.length - 1)] + HEAT_BY_SIZE[size(looks)] - (green ? 1 : 0), 0, HEAT_NAMES.length - 1);
    }

    public static InDish inDish(Looks looks, boolean green) {
        return new InDish(heat(looks, green), green ? Optional.of(Flavor.BITTER) : Optional.empty(), itemColor(looks, green) & 0xFFFFFF);
    }

    /** Of a picked one, as opaque ARGB. */
    public static int itemColor(Looks looks, boolean green) {
        return green ? GREENS[colorKind(looks)] : color(looks, 0);
    }

    /** Such as "Small, long, red, fiery", or "Small, long, red, picked green, hot". */
    static Component describe(Looks looks, boolean green) {
        return Component.translatable(green ? "chili.kithplants.green" : "chili.kithplants",
                name("size", SIZE_NAMES[size(looks)]), name("form", FORMS[form(looks)]),
                name("color", COLOR_NAMES[colorKind(looks)]), name("heat", HEAT_NAMES[heat(looks, green)])).withStyle(ChatFormatting.GRAY);
    }

    private static Component name(String trait, String value) {
        return Component.translatable("chili.kithplants." + trait + "." + value);
    }

    private static int colorKind(Looks looks) {
        return looks.color() % GRADIENTS.length;
    }

    /** What a ripe one looks like. From a plant that is out of place, that is still greenish. */
    public static int color(Looks looks, int off) {
        return GRADIENTS[colorKind(looks)][Math.min(off, ChiliShape.WORST)];
    }

    public static int color(Looks looks, int off, int age) {
        return age == ChiliBlock.RIPE ? color(looks, off)
                : age == ChiliBlock.GREEN ? GREENS[colorKind(looks)] : UNRIPE;
    }

    /** The part with the leaves of one section: the better the climate, the fuller it is. */
    public static String leaves(int off) {
        return off <= 1 ? "leaves_full" : off <= 3 ? "leaves" : "leaves_sparse";
    }
}
