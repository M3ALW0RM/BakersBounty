package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What the numbers in {@link Strain} stand for on a bean. All legumes are this one plant: the shape of its beans and whether
 * it climbs decide which one it is called. {@link Looks#taste} is how tall it gets and {@link Strain#strength} how its roots
 * are, because both come in steps. Where all this comes
 * from is in {@link Genes}. Add shapes to the end, or existing varieties change.
 */
public final class BeanLooks {

    /** Each has a pod and an icon. */
    public static final String[] SHAPES = {"kidney", "round", "flat", "broad"};
    private static final int ROUND = 1;
    /** What they can turn out to be, each with its own icons for dry beans. Flat ones are lentils. */
    public static final List<String> KINDS = List.of("kidney", "pea", "chickpea", "flat", "broad");
    public static final int SIZES = 3;

    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    /** Grams of one bean of each size, and how many there are in a pod. */
    private static final int[] WEIGHTS = {5, 10, 15};
    private static final int[] IN_POD = {4, 3, 2};
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    private static final float[] SCALES = {0.8F, 1, 1.2F};

    /** From light to dark, all in colors that real beans have. Two genes pick one, and the first hides the others. */
    private static final int[][] GRADIENTS = {
            {0xFFEBDCB8, 0xFFB87D50, 0xFF7A4428, 0xFF4A3026},
            {0xFFEBC6B4, 0xFFC46450, 0xFF8C2C30, 0xFF561C26},
            {0xFFF0E8B4, 0xFFD8B450, 0xFF8C9646, 0xFF4A6034},
            {0xFFECEAE6, 0xFF968C96, 0xFF5A4664, 0xFF332B3B}};
    private static final int BROWNS = 0;
    private static final int REDS = 1;
    private static final int GREENS = 2;
    private static final int DARKS = 3;
    /** Three genes say how dark a copy is, and count 4, 2 and 1. Both copies add up, so a bean is in between its parents. */
    private static final int SHADE_GENES = 3;
    private static final int COPY_SHADES = 1 << SHADE_GENES;
    private static final int SHADES = 2 * COPY_SHADES - 1;
    static final int COLOR_GENES = SHADE_GENES + 2;
    static final int COLOR_COPIES = 1 << COLOR_GENES;
    private static final int COLORS = GRADIENTS.length * SHADES;
    /** Of one copy. */
    private static final int WILD_SHADE = 3;

    /** Words for colors. A bean is called by the nearest one. */
    private enum Word {
        BROWN(0xA06440), DARK_BROWN(0x50301F), TAN(0xCCA678), CREAM(0xEEE0B8), WHITE(0xECEAE6), GRAY(0x968C96), BLACK(0x2C2630), MAROON(0x642028),
        RED(0xA83C38), PINK(0xDCA08C), GOLDEN(0xD8B450), OLIVE(0x8C9646), GREEN(0x506437), PURPLE(0x5A4664);

        private final int color;

        Word(int color) {
            this.color = color;
        }
    }

    private static final Word[] WORDS = new Word[COLORS];
    private static final int GREEN_POD = 0xFFA6D65A;
    private static final int GOLD_POD = 0xFFF0D850;
    private static final int PURPLE_POD = 0xFF6E4188;
    private static final int DRY_POD = 0xFFF3E4B2;

    /** Spots on a bean. Each is a number, 0 for none, and {@link Looks#pattern} holds them all. */
    public static final int SPOTS = 4;
    private static final int SPOT_SIZES = 3;
    /** Places on a bean in each direction. */
    private static final int PLACES = 8;
    private static final int SPOT_KINDS = SPOT_SIZES * PLACES * PLACES + 1;
    /** Of half a bean. */
    private static final float[] SPOT_RADII = {0.2F, 0.3F, 0.42F};
    /** No spot is right at the edge. */
    private static final float SPOT_REACH = 0.85F;
    private static final int LIGHT = 0xFFF3E6CC;

    public static final int TALLEST = 3;
    private static final int BUSH = TALLEST - 1;

    private static final String[] ROOT_NAMES = {"deep", "medium", "shallow"};
    /** By roots and by how tall the plant got, in its own climate. What doesn't go into the soil goes into pods. */
    private static final int[][] PODS = {{1, 2, 3}, {3, 4, 6}, {4, 6, 9}};
    /** In one block of the plant. */
    public static final int MOST_PODS = 4;
    /** By how many steps the climate is off. */
    private static final float[] BY_CLIMATE = {1, 0.85F, 0.7F, 0.55F, 0.4F, 0.3F};

    /** From the jungle. Those that grow there each have spots of their own, and these are for a bean out of nowhere. */
    public static final Strain WILD = new Strain(new Climate(3, 2), new Looks(0, 0, 0, 0, pattern(spot(1, 2, 2), spot(0, 5, 3), spot(1, 4, 6), 0), ""));

    /** One of each of the others, for the creative tab: peas, chickpeas, lentils and broad beans. They suit a mild, wet climate. */
    public static final List<Strain> LEGUMES = List.of(
            new Strain(new Climate(2, 2), new Looks(0, ROUND, color(GREENS, 9), 1, 0, ""), 1),
            new Strain(new Climate(2, 1), new Looks(1, ROUND, color(BROWNS, 2), BUSH, 0, ""), 1),
            new Strain(new Climate(2, 1), new Looks(0, 2, color(REDS, 5), BUSH, 0, ""), 2),
            new Strain(new Climate(2, 2), new Looks(2, 3, color(GREENS, 2), 0, pattern(spot(2, 1, 2), 0, 0, 0), ""), 1));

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

    static int color(Looks looks) {
        return looks.color() % COLORS;
    }

    /** The number for a shade from 0 to 14, which is 0 for that of the wild bean. */
    private static int color(int gradient, int shade) {
        return gradient * SHADES + Math.floorMod(shade - 2 * WILD_SHADE, SHADES);
    }

    private static int shadeOf(int color) {
        return (color + 2 * WILD_SHADE) % SHADES;
    }

    /** What two copies of the genes look like. They are bits, set where a copy is not the wild one. */
    static int mixColor(int copy, int other) {
        return color((copy & other) >> SHADE_GENES & GRADIENTS.length - 1, shadeIn(copy) + shadeIn(other));
    }

    private static int shadeIn(int copy) {
        return copy % COPY_SHADES ^ WILD_SHADE;
    }

    /** Two copies that look like this, as much alike as can be. */
    static int colorCopy(Looks looks, boolean second) {
        int shade = (shadeOf(color(looks)) + (second ? 1 : 0)) / 2;
        return color(looks) / SHADES << SHADE_GENES | shade ^ WILD_SHADE;
    }

    /** The number for a spot of this size at this place. Bigger ones have higher numbers. */
    private static int spot(int size, int x, int y) {
        return (size * PLACES + y) * PLACES + x + 1;
    }

    static int randomSpot(RandomSource random) {
        return 1 + random.nextInt(SPOT_KINDS - 1);
    }

    static int pattern(int... spots) {
        int pattern = 0;
        for (int spot = SPOTS - 1; spot >= 0; spot--) {
            pattern = pattern * SPOT_KINDS + spots[spot];
        }
        return pattern;
    }

    static int spot(Looks looks, int spot) {
        int pattern = looks.pattern();
        for (int i = 0; i < spot; i++) {
            pattern /= SPOT_KINDS;
        }
        return pattern % SPOT_KINDS;
    }

    /**
     * Whether there is a spot here on a bean with this pattern.
     *
     * @param x     from -1 at its left edge to 1 at its right
     * @param y     from -1 at its top
     * @param pixel half of one, so that a small spot never falls between them
     */
    public static boolean isSpotted(Looks looks, float x, float y, float pixelX, float pixelY) {
        for (int i = 0; i < SPOTS; i++) {
            int spot = spot(looks, i) - 1;
            if (spot < 0) {
                continue;
            }
            // From places on a square to places on an oval
            float square = (spot % PLACES * 2 + 1F) / PLACES - 1;
            float down = (spot / PLACES % PLACES * 2 + 1F) / PLACES - 1;
            float dx = Math.abs(x - square * Mth.sqrt(1 - down * down / 2) * SPOT_REACH);
            float dy = Math.abs(y - down * Mth.sqrt(1 - square * square / 2) * SPOT_REACH);
            float radius = SPOT_RADII[spot / (PLACES * PLACES)];
            if (dx * dx + dy * dy <= radius * radius || dx <= pixelX && dy <= pixelY) {
                return true;
            }
        }
        return false;
    }

    /** Blocks it is bred to climb, or 1 for a bush. */
    public static int height(Looks looks) {
        return TALLEST - Math.min(looks.taste(), BUSH);
    }

    /** One of {@link #KINDS}, for the texts and the icons. */
    public static String legume(Looks looks) {
        int shape = shape(looks);
        return shape == ROUND && height(looks) == 1 ? "chickpea" : shape == ROUND ? "pea" : SHAPES[shape];
    }

    public static Component name(Looks looks, boolean green) {
        return Component.translatable((green ? "item.kithplants.green_bean." : "item.kithplants.bean.") + legume(looks));
    }

    // Growing

    static int roots(Strain strain) {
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
        return shown(color(looks));
    }

    private static int shown(int color) {
        int[] gradient = GRADIENTS[color / SHADES];
        float at = (float) shadeOf(color) / (SHADES - 1) * (gradient.length - 1);
        int from = Math.min((int) at, gradient.length - 2);
        return FastColor.ARGB32.lerp(at - from, gradient[from], gradient[from + 1]);
    }

    private static Word word(Looks looks) {
        int color = color(looks);
        if (WORDS[color] == null) {
            WORDS[color] = Arrays.stream(Word.values()).min(Comparator.comparingDouble(word -> difference(shown(color), word.color))).orElseThrow();
        }
        return WORDS[color];
    }

    private static boolean hasGoldPods(Looks looks) {
        return word(looks) == Word.GOLDEN;
    }

    private static boolean hasPurplePods(Looks looks) {
        return word(looks) == Word.PURPLE || word(looks) == Word.BLACK;
    }

    /** As the eye sees it, more or less. */
    private static double difference(int one, int other) {
        double red = FastColor.ARGB32.red(one) - FastColor.ARGB32.red(other);
        double green = FastColor.ARGB32.green(one) - FastColor.ARGB32.green(other);
        double blue = FastColor.ARGB32.blue(one) - FastColor.ARGB32.blue(other);
        double warm = (FastColor.ARGB32.red(one) + FastColor.ARGB32.red(other)) / 512.0;
        return (2 + warm) * red * red + 4 * green * green + (3 - warm) * blue * blue;
    }

    /** Of the spots: darker on a light bean and light on a dark one. */
    public static int markColor(Looks looks) {
        int color = beanColor(looks);
        int brightness = (FastColor.ARGB32.red(color) * 3 + FastColor.ARGB32.green(color) * 6 + FastColor.ARGB32.blue(color)) / 10;
        return brightness > 95 ? FastColor.ARGB32.multiply(color, 0xFF705858) : FastColor.ARGB32.lerp(0.7F, color, LIGHT);
    }

    public static int flowerColor(Looks looks) {
        return FastColor.ARGB32.lerp(0.45F, beanColor(looks), 0xFFFFFFFF);
    }

    public static int podColor(Looks looks, boolean dry) {
        return dry ? DRY_POD : hasGoldPods(looks) ? GOLD_POD : hasPurplePods(looks) ? PURPLE_POD : GREEN_POD;
    }

    // In the kitchen

    public static InDish inDish(Looks looks, boolean green) {
        return new InDish(green ? 1 : 0, Optional.empty(), (green ? podColor(looks, false) : beanColor(looks)) & 0xFFFFFF,
                Optional.of("ingredient.kithplants." + (green ? "green_bean." : "bean.") + legume(looks)));
    }

    /** All that can be seen of a strain on a green pod. The rest shows once one has dried, and pods that look the same stack. */
    public static Strain seenOnPod(Strain strain) {
        Looks looks = strain.looks();
        int color = hasGoldPods(looks) ? color(GREENS, 5) : hasPurplePods(looks) ? color(DARKS, 9) : 0;
        return new Strain(WILD.suits(), new Looks(0, shape(looks), color, height(looks) == 1 ? BUSH : 0, 0, looks.name()));
    }

    /** Such as "Small, brown, spotted". */
    public static Component describeLooks(Looks looks) {
        return Component.translatable("bean.kithplants", trait("size", SIZE_NAMES[size(looks)]), trait("color", word(looks).name().toLowerCase(Locale.ROOT)),
                trait("pattern", looks.pattern() == 0 ? "solid" : "spotted")).withStyle(ChatFormatting.GRAY);
    }

    /** Such as "Climbs 3, deep roots". */
    public static Component describeGrowth(Strain strain) {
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
