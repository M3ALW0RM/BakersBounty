package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * What the numbers in {@link Strain} stand for on a bean. All legumes are this one plant: the shape of its beans and whether
 * it climbs decide which one it is called. {@link Looks#taste} is how tall it gets and {@link Strain#strength} how its roots
 * are, because both change a step at a time. Add shapes, colors and patterns to the end, or existing varieties change.
 */
public final class BeanLooks {

    /** Each has a pod and an icon. */
    public static final String[] SHAPES = {"kidney", "round", "flat", "broad"};
    private static final int ROUND = 1;

    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    /** Grams of one bean of each size, and how many there are in a pod. */
    private static final int[] WEIGHTS = {5, 10, 15};
    private static final int[] IN_POD = {4, 3, 2};
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    private static final float[] SCALES = {0.8F, 1, 1.2F};

    private static final String[] COLOR_NAMES = {"brown", "white", "red", "black", "gold", "green"};
    private static final int BLACK = 3;
    private static final int GOLD = 4;
    private static final int GREEN = 5;
    private static final int[] BEANS = {0xFF9A6238, 0xFFEFE6CF, 0xFF9C2A2A, 0xFF35303A, 0xFFE0B04A, 0xFF8DAA4C};
    /** What a pattern is drawn in, over the color. */
    private static final int[] MARKS = {0xFF4E2B18, 0xFF8A4A3A, 0xFFEBC9A8, 0xFFD8CFC4, 0xFF8A5A1E, 0xFF44602A};
    private static final int[] FLOWERS = {0xFFF2C9DC, 0xFFFFFFFF, 0xFFE0455A, 0xFF8C5FC0, 0xFFF6DF7A, 0xFFF3F7E2};
    private static final int GREEN_POD = 0xFFA6D65A;
    private static final int GOLD_POD = 0xFFF0D850;
    private static final int PURPLE_POD = 0xFF6E4188;
    private static final int DRY_POD = 0xFFF3E4B2;

    /** Every one but the plain one has a layer over the icon. */
    public static final String[] PATTERNS = {"speckled", "plain", "eyed", "two_tone"};

    public static final int TALLEST = 3;
    private static final int BUSH = TALLEST - 1;

    private static final String[] ROOT_NAMES = {"deep", "medium", "shallow"};
    /** By roots and by how tall the plant got, in its own climate. What doesn't go into the soil goes into pods. */
    private static final int[][] PODS = {{1, 2, 3}, {3, 4, 6}, {4, 6, 9}};
    /** In one block of the plant. */
    public static final int MOST_PODS = 4;
    /** By how many steps the climate is off. */
    private static final float[] BY_CLIMATE = {1, 0.85F, 0.7F, 0.55F, 0.4F, 0.3F};

    static final Looks.Kinds KINDS = new Looks.Kinds(SIZE_NAMES.length, SHAPES.length, BEANS.length, TALLEST, PATTERNS.length, ROOT_NAMES.length);

    /** From the jungle. */
    public static final Strain WILD = new Strain(new Climate(3, 2), Looks.WILD);

    /** One of each of the others, for the creative tab: peas, chickpeas, lentils and broad beans. They suit a mild, wet climate. */
    public static final List<Strain> LEGUMES = List.of(
            new Strain(new Climate(2, 2), new Looks(0, ROUND, GREEN, 1, 1, ""), 1),
            new Strain(new Climate(2, 1), new Looks(1, ROUND, GOLD, BUSH, 1, ""), 1),
            new Strain(new Climate(2, 1), new Looks(0, 2, 2, BUSH, 1, ""), 2),
            new Strain(new Climate(2, 2), new Looks(2, 3, GREEN, 0, 3, ""), 1));

    /** Grams of one green pod, whatever will be in it. */
    public static final int POD_WEIGHT = 10;

    private BeanLooks() {
    }

    public static Strain of(ItemStack stack) {
        Strain strain = Strain.of(stack);
        return strain == null ? WILD : strain;
    }

    // What kind it is

    public static int shape(Looks looks) {
        return looks.form() % SHAPES.length;
    }

    public static int size(Looks looks) {
        return Math.min(looks.size(), WEIGHTS.length - 1);
    }

    public static int pattern(Looks looks) {
        return looks.pattern() % PATTERNS.length;
    }

    private static int color(Looks looks) {
        return looks.color() % BEANS.length;
    }

    /** Blocks it is bred to climb, or 1 for a bush. */
    public static int height(Looks looks) {
        return TALLEST - Math.min(looks.taste(), BUSH);
    }

    /** Such as "pea" or "chickpea", for the texts. */
    private static String legume(Looks looks) {
        int shape = shape(looks);
        return shape == ROUND && height(looks) == 1 ? "chickpea" : shape == ROUND ? "pea" : SHAPES[shape];
    }

    static Component name(Looks looks, boolean green) {
        return Component.translatable((green ? "item.kithplants.green_bean." : "item.kithplants.bean.") + legume(looks));
    }

    // Growing

    private static int roots(Strain strain) {
        return Math.min(strain.strength(), ROOT_NAMES.length - 1);
    }

    /** Whether it feeds this block next to its foot. */
    static boolean feeds(Strain strain, int x, int z) {
        return switch (roots(strain)) {
            case 0 -> true;
            case 1 -> x == 0 || z == 0;
            default -> false;
        };
    }

    /**
     * In one block of the plant.
     *
     * @param height how tall it got
     * @param off    how many steps the climate is off. Even far from home there is always one pod
     */
    static int pods(Strain strain, int section, int height, int off) {
        int all = Math.max(1, Math.round(PODS[roots(strain)][height - 1] * BY_CLIMATE[Math.clamp(off, 0, BY_CLIMATE.length - 1)]));
        return all / height + (section < all % height ? 1 : 0);
    }

    /** How many times as long as the smallest its pods take to fill. */
    static float fillingTime(Looks looks) {
        return FILLING_TIMES[size(looks)];
    }

    static int beansInPod(Looks looks) {
        return IN_POD[size(looks)];
    }

    public static int weight(Looks looks) {
        return WEIGHTS[size(looks)];
    }

    /** How big its pods are. */
    public static float scale(Looks looks) {
        return SCALES[size(looks)];
    }

    // Colors, as opaque ARGB

    public static int beanColor(Looks looks) {
        return BEANS[color(looks)];
    }

    public static int markColor(Looks looks) {
        return MARKS[color(looks)];
    }

    public static int flowerColor(Looks looks) {
        return FLOWERS[color(looks)];
    }

    public static int podColor(Looks looks, boolean dry) {
        return dry ? DRY_POD : switch (color(looks)) {
            case GOLD -> GOLD_POD;
            case BLACK -> PURPLE_POD;
            default -> GREEN_POD;
        };
    }

    // In the kitchen

    public static InDish inDish(Looks looks, boolean green) {
        return new InDish(green ? 1 : 0, Optional.empty(), (green ? podColor(looks, false) : beanColor(looks)) & 0xFFFFFF,
                Optional.of("ingredient.kithplants." + (green ? "green_bean." : "bean.") + legume(looks)));
    }

    /** All that can be seen of a strain on a green pod. The rest shows once one has dried, and pods that look the same stack. */
    public static Strain seenOnPod(Strain strain) {
        Looks looks = strain.looks();
        int color = color(looks) == GOLD || color(looks) == BLACK ? color(looks) : GREEN;
        return new Strain(WILD.suits(), new Looks(0, shape(looks), color, height(looks) == 1 ? BUSH : 0, 0, looks.name()));
    }

    /** Such as "Small, brown, speckled". */
    static Component describeLooks(Looks looks) {
        return Component.translatable("bean.kithplants", trait("size", SIZE_NAMES[size(looks)]), trait("color", COLOR_NAMES[color(looks)]),
                trait("pattern", PATTERNS[pattern(looks)])).withStyle(ChatFormatting.GRAY);
    }

    /** Such as "Climbs 3, deep roots". */
    static Component describeGrowth(Strain strain) {
        int height = height(strain.looks());
        return Component.translatable("bean.kithplants.growth",
                height == 1 ? Component.translatable("bean.kithplants.bush") : Component.translatable("bean.kithplants.climbs", height),
                trait("roots", ROOT_NAMES[roots(strain)])).withStyle(ChatFormatting.GRAY);
    }

    private static Component trait(String trait, String value) {
        return Component.translatable("bean.kithplants." + trait + "." + value);
    }

    /** Everything about one follows from its strain. This writes it down for recipes, which know nothing of beans. */
    static void applyTo(ItemStack stack, boolean green) {
        Looks looks = stack.getOrDefault(Foodways.STRAIN, WILD).looks();
        stack.set(Foodways.WEIGHT, green ? POD_WEIGHT : weight(looks));
        stack.set(Foodways.IN_DISH, inDish(looks, green));
    }
}
