package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * What the numbers in a {@link Strain} stand for on a tree. The color is that of the fruit and the pattern that of the
 * leaves. Add colors to the end, or existing varieties change.
 *
 * <p>A stronger trunk bears less on each branch, which is why people graft (Benji's rule). On a graft only its fruit
 * counts, and the trunk's strength and climate serve every branch on it.
 */
public final class TreeLooks {

    /** Grams of one fruit or nut of each size. */
    private static final int[] WEIGHTS = {10, 20, 30};
    private static final String[] SIZE_NAMES = {"small", "medium", "large"};
    private static final float[] FILLING_TIMES = {1, 1.5F, 2};
    /** How big it is on the tree. */
    private static final float[] SCALES = {0.7F, 0.9F, 1.15F};

    private static final String[] STRENGTH_NAMES = {"frail", "slender", "sturdy", "mighty"};
    /** On each branch, by the strength of the tree that the branch grew on first. */
    private static final int[] FRUITS = {6, 3, 2, 1};
    public static final int MOST_FRUITS = FRUITS[0];
    /** How much of that a branch bears, by how many steps the climate is off for the trunk. */
    private static final float[] BY_CLIMATE = {1, 0.85F, 0.7F, 0.55F, 0.4F, 0.3F};

    private static final String[] LEAF_NAMES = {"green", "golden", "copper"};
    // Laid over the grass color. The first is only a shade deeper
    private static final int[] LEAF_COLORS = {0xFFA9CF86, 0xFFD9BE4A, 0xFF8A4A44};
    private static final float[] LEAF_SHARES = {0, 0.75F, 0.8F};

    private static final int[] SHELLS = {0xFF8A4B25, 0xFF54281C, 0xFFB9793A};
    private static final String[] SHELL_NAMES = {"brown", "dark", "golden"};
    private static final int NUT_FLESH = 0xF0DDA6;
    private static final int ROASTED_FLESH = 0xE0B566;
    private static final String[] NUT_TASTES = {"mild", "sweet", "honeyed"};

    private static final int[] SKINS = {0xFF5B3A86, 0xFFC0313C, 0xFFEDB93C, 0xFF9DBB45};
    private static final String[] SKIN_NAMES = {"purple", "red", "golden", "green"};
    private static final String[] PLUM_TASTES = {"tart", "tangy", "sweet"};

    /** How many wild plums are red, how many green, and how many a step sweeter. The rest has to be bred. */
    private static final float WILD_RED = 0.15F;
    private static final float WILD_GREEN = 0.15F;
    private static final float WILD_TANGY = 0.2F;
    private static final int RED = 1;
    private static final int GREEN = 3;

    private static final Looks.Kinds CHESTNUTS = new Looks.Kinds(WEIGHTS.length, 1, SHELLS.length, NUT_TASTES.length, LEAF_NAMES.length, FRUITS.length);
    private static final Looks.Kinds PLUMS = new Looks.Kinds(WEIGHTS.length, 1, SKINS.length, PLUM_TASTES.length, LEAF_NAMES.length, FRUITS.length);

    private TreeLooks() {
    }

    static Looks.Kinds kinds(TreeKind kind) {
        return kind == TreeKind.PLUM ? PLUMS : CHESTNUTS;
    }

    /** What a tree in the wild is like. Plums vary a little, so that each one is worth a look (Benji's call). */
    static Strain wild(TreeKind kind, int strength, RandomSource random) {
        Looks looks = kind.getWild().looks();
        if (kind == TreeKind.PLUM) {
            float roll = random.nextFloat();
            int color = roll < WILD_RED ? RED : roll < WILD_RED + WILD_GREEN ? GREEN : looks.color();
            int taste = random.nextFloat() < WILD_TANGY ? 1 : looks.taste();
            looks = new Looks(looks.size(), looks.form(), color, taste, looks.pattern(), looks.name());
        }
        return new Strain(kind.getWild().suits(), looks, strength);
    }

    public static int size(Looks looks) {
        return Math.min(looks.size(), WEIGHTS.length - 1);
    }

    private static int taste(Looks looks) {
        return Math.min(looks.taste(), NUT_TASTES.length - 1);
    }

    public static int strength(Strain strain) {
        return Math.min(strain.strength(), FRUITS.length - 1);
    }

    public static float scale(Looks looks) {
        return SCALES[size(looks)];
    }

    public static int weight(Looks looks) {
        return WEIGHTS[size(looks)];
    }

    /** How many times as long as the smallest it takes to ripen. */
    static float fillingTime(Looks looks) {
        return FILLING_TIMES[size(looks)];
    }

    /** @param off how many steps the climate is off from what the trunk likes */
    public static int fruits(Strain branch, int off) {
        return Math.max(1, Math.round(FRUITS[strength(branch)] * BY_CLIMATE[Math.clamp(off, 0, BY_CLIMATE.length - 1)]));
    }

    // Colors, as opaque ARGB

    private static int[] colors(TreeKind kind) {
        return kind == TreeKind.PLUM ? SKINS : SHELLS;
    }

    public static int fruitColor(TreeKind kind, Looks looks) {
        return colors(kind)[looks.color() % colors(kind).length];
    }

    public static int leafColor(Looks looks, int grass) {
        int leaf = looks.pattern() % LEAF_COLORS.length;
        int green = FastColor.ARGB32.multiply(FastColor.ARGB32.opaque(grass), LEAF_COLORS[0]);
        return FastColor.ARGB32.lerp(LEAF_SHARES[leaf], green, LEAF_COLORS[leaf]);
    }

    // Items

    public static Strain of(ItemStack stack, TreeKind kind) {
        Strain strain = Strain.of(stack);
        return strain == null ? kind.getWild() : strain;
    }

    /** Plums get sweeter as they get less sour. */
    public static InDish inDish(TreeKind kind, Looks looks, boolean roasted) {
        int dots = taste(looks) + 1;
        return kind == TreeKind.PLUM
                ? new InDish(dots, dots < PLUM_TASTES.length ? Optional.of(Flavor.SOUR) : Optional.empty(), fruitColor(kind, looks) & 0xFFFFFF)
                : new InDish(dots, Optional.empty(), roasted ? ROASTED_FLESH : NUT_FLESH);
    }

    public static FoodProperties food(Looks looks) {
        return new FoodProperties.Builder().nutrition(1 + size(looks)).saturationModifier(0.4F).build();
    }

    /** Half as filling, but never nothing. */
    public static FoodProperties halfFood(Looks looks) {
        FoodProperties whole = food(looks);
        int nutrition = Math.max(1, whole.nutrition() / 2);
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(whole.saturation() / 2 / (2 * nutrition)).fast().build();
    }

    /** Everything about a fruit or nut follows from its strain. This writes it down for recipes. */
    static void applyTo(ItemStack stack, TreeKind kind, boolean roasted) {
        Looks looks = of(stack, kind).looks();
        int weight = weight(looks);
        stack.set(Foodways.WEIGHT, weight);
        stack.set(DataComponents.MAX_STACK_SIZE, Math.min(Item.DEFAULT_MAX_STACK_SIZE, KithPlants.MAX_STACK_WEIGHT / weight));
        stack.set(Foodways.IN_DISH, inDish(kind, looks, roasted));
        if (stack.has(DataComponents.FOOD)) {
            stack.set(DataComponents.FOOD, food(looks));
        }
    }

    // Text

    /** Such as "Small, purple, tart". */
    public static MutableComponent describe(TreeKind kind, Looks looks) {
        String[] colors = kind == TreeKind.PLUM ? SKIN_NAMES : SHELL_NAMES;
        String[] tastes = kind == TreeKind.PLUM ? PLUM_TASTES : NUT_TASTES;
        return Component.translatable("tree.kithplants", name("size", SIZE_NAMES[size(looks)]),
                name("color", colors[looks.color() % colors.length]), name("taste", tastes[taste(looks)])).withStyle(ChatFormatting.GRAY);
    }

    /** With a line on what grows from it, such as "Frail trunk, green leaves, 6 nuts per branch". A graft has no use for its trunk. */
    static void describe(List<Component> lines, TreeKind kind, Strain strain, boolean graft) {
        lines.add(describe(kind, strain.looks()));
        Component leaves = name("leaf", LEAF_NAMES[strain.looks().pattern() % LEAF_NAMES.length]);
        int count = fruits(strain, 0);
        String key = "tree.kithplants.fruits." + kind.key();
        Component fruits = count == 1 ? Component.translatable(key + ".one") : Component.translatable(key, count);
        lines.add((graft ? Component.translatable("tree.kithplants.branch", leaves, fruits)
                : Component.translatable("tree.kithplants.whole", name("trunk", STRENGTH_NAMES[strength(strain)]), leaves, fruits)).withStyle(ChatFormatting.GRAY));
    }

    /** All that can be seen on a branch that hasn't borne. */
    static void describeUnproven(List<Component> lines, Strain strain) {
        lines.add(Component.translatable("tree.kithplants.unproven", name("leaf", LEAF_NAMES[strain.looks().pattern() % LEAF_NAMES.length]))
                .withStyle(ChatFormatting.GRAY));
    }

    private static Component name(String trait, String value) {
        return Component.translatable("tree.kithplants." + trait + "." + value);
    }
}
