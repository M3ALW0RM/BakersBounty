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
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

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

    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    /** Grams of one bean of each size, and how many there are in a pod. */
    private static final int[] WEIGHTS = {5, 10, 15};
    private static final int[] IN_POD = {4, 3, 2};
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    private static final float[] SCALES = {0.8F, 1, 1.2F};

    /** Of each of red, green and blue. They count 4, 2 and 1. */
    private static final int GENES_PER_CHANNEL = 3;
    static final int COLOR_GENES = 3 * GENES_PER_CHANNEL;
    static final int COLORS = 1 << COLOR_GENES;
    private static final int LEVELS = 1 << GENES_PER_CHANNEL;
    /** The darkest level, and how much each one adds. */
    private static final int DARKEST = 34;
    private static final int BRIGHTER = 30;
    /** Brown. Levels from 0 to 7 of red, green and blue. */
    private static final int WILD_COLOR = levels(4, 2, 1);

    /** Words for colors. A bean is called by the nearest one. */
    private enum Shade {
        BROWN(0x9A5E40), TAN(0xC09A68), CREAM(0xF0E0B8), WHITE(0xF4F4F4), GRAY(0x828282), BLACK(0x2C282C), MAROON(0x642630),
        RED(0xB82C2C), PINK(0xF096B4), ORANGE(0xE6822C), GOLDEN(0xE0BC46), LIME(0xA0E040), GREEN(0x50963C), OLIVE(0x78783A),
        MINT(0x8CF0AA), TEAL(0x32968C), SKY(0x78BEF0), BLUE(0x3C50C8), NAVY(0x282D6E), PURPLE(0x783C96), LILAC(0xBE96EB), MAGENTA(0xD23CB4);

        private final int color;

        Shade(int color) {
            this.color = color;
        }
    }

    private static final Shade[] SHADES = new Shade[COLORS];
    private static final Set<Shade> GOLD_PODS = EnumSet.of(Shade.GOLDEN, Shade.ORANGE, Shade.LIME);
    private static final Set<Shade> PURPLE_PODS = EnumSet.of(Shade.BLACK, Shade.NAVY, Shade.BLUE, Shade.PURPLE, Shade.LILAC, Shade.MAGENTA);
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
            new Strain(new Climate(2, 2), new Looks(0, ROUND, color(3, 5, 1), 1, 0, ""), 1),
            new Strain(new Climate(2, 1), new Looks(1, ROUND, color(6, 5, 3), BUSH, 0, ""), 1),
            new Strain(new Climate(2, 1), new Looks(0, 2, color(5, 2, 1), BUSH, 0, ""), 2),
            new Strain(new Climate(2, 2), new Looks(2, 3, color(4, 5, 2), 0, pattern(spot(2, 1, 2), 0, 0, 0), ""), 1));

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

    /** Which genes of the color aren't the wild ones, as bits. */
    static int color(Looks looks) {
        return looks.color() % COLORS;
    }

    private static int levels(int red, int green, int blue) {
        return (red * LEVELS + green) * LEVELS + blue;
    }

    /** From levels from 0 to 7. */
    private static int color(int red, int green, int blue) {
        return levels(red, green, blue) ^ WILD_COLOR;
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

    /** Such as "pea" or "chickpea", for the texts. */
    private static String legume(Looks looks) {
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
        int levels = color ^ WILD_COLOR;
        return FastColor.ARGB32.color(shown(levels, 2), shown(levels, 1), shown(levels, 0));
    }

    private static int shown(int levels, int channel) {
        return DARKEST + (levels >> channel * GENES_PER_CHANNEL) % LEVELS * BRIGHTER;
    }

    /** The word for its color. */
    private static Shade shade(Looks looks) {
        int color = color(looks);
        if (SHADES[color] == null) {
            SHADES[color] = Arrays.stream(Shade.values()).min(Comparator.comparingDouble(shade -> difference(shown(color), shade.color))).orElseThrow();
        }
        return SHADES[color];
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
        return dry ? DRY_POD : GOLD_PODS.contains(shade(looks)) ? GOLD_POD : PURPLE_PODS.contains(shade(looks)) ? PURPLE_POD : GREEN_POD;
    }

    // In the kitchen

    public static InDish inDish(Looks looks, boolean green) {
        return new InDish(green ? 1 : 0, Optional.empty(), (green ? podColor(looks, false) : beanColor(looks)) & 0xFFFFFF,
                Optional.of("ingredient.kithplants." + (green ? "green_bean." : "bean.") + legume(looks)));
    }

    /** All that can be seen of a strain on a green pod. The rest shows once one has dried, and pods that look the same stack. */
    public static Strain seenOnPod(Strain strain) {
        Looks looks = strain.looks();
        int color = GOLD_PODS.contains(shade(looks)) ? color(6, 5, 1) : PURPLE_PODS.contains(shade(looks)) ? color(2, 1, 4) : 0;
        return new Strain(WILD.suits(), new Looks(0, shape(looks), color, height(looks) == 1 ? BUSH : 0, 0, looks.name()));
    }

    /** Such as "Small, brown, spotted". */
    public static Component describeLooks(Looks looks) {
        return Component.translatable("bean.kithplants", trait("size", SIZE_NAMES[size(looks)]), trait("color", shade(looks).name().toLowerCase(Locale.ROOT)),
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
