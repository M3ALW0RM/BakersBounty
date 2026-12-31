package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.kithplants.KithPlants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * What the numbers in {@link Looks} stand for on garlic: the size is that of its cloves, the form is how many of them
 * make a bulb, the color is that of its skin,
 * and the pattern is whether that is streaked. Add skins to the end, or existing varieties change.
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
    /** On a plant that sprouted again, because the cloves of the old bulb crowd each other. */
    private static final float GROWN_BACK = 0.5F;
    /** What goes into the scape goes into the bulb once that is cut off: one clove more for this many. */
    private static final float CLOVES_PER_EXTRA = 4;
    /** One to plant again and one to use, even from the worst. */
    private static final int FEWEST_CLOVES = 2;

    private static final int[] SKINS = {0xFFF4EEDF, 0xFFA06CB4, 0xFFE59A9C, 0xFFD6A44E};
    private static final String[] SKIN_NAMES = {"white", "purple", "pink", "golden"};
    /** Of the streaks on each of the skins. */
    private static final int[] STREAKS = {0xFF9A5CA8, 0xFF54306E, 0xFFB03A56, 0xFF95522A};
    /** Whatever the skin, garlic is pale inside. */
    private static final int FLESH = 0xF3E8C4;

    /** What roasting turns the skin and the inside toward. */
    private static final int ROASTED = 0xFFA8692E;
    private static final float ROASTED_SHARE = 0.55F;
    private static final int ROASTED_FLESH = 0xC98F45;

    /** From the wild one, which is strong, to mild. */
    private static final int[] DOTS = {3, 2, 1};
    private static final String[] STRENGTH_NAMES = {"strong", "medium", "mild"};

    public static final Looks.Kinds KINDS = new Looks.Kinds(WEIGHTS.length, CLOVES.length, SKINS.length, DOTS.length, 2);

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

    /** Roasting takes a step off, but never all of it (Benji's rule). */
    private static int strength(Looks looks, boolean roasted) {
        return Math.min(looks.taste() + (roasted ? 1 : 0), DOTS.length - 1);
    }

    /** Grams of one clove. */
    public static int weight(Looks looks) {
        return WEIGHTS[size(looks)];
    }

    /** In a bulb that lacked nothing, on a plant that was left alone. */
    public static int bredCloves(Looks looks) {
        return CLOVES[form(looks)];
    }

    /**
     * How many cloves fill out.
     *
     * @param off   how many steps the climate is off from what the plant likes
     * @param crowd how many grew in the block, itself included
     * @param cut   whether its scape was cut off in time
     * @param old   whether the plant has died back before
     */
    public static int cloves(Looks looks, int off, int crowd, boolean cut, boolean old) {
        float share = BY_CLIMATE[Math.min(off, BY_CLIMATE.length - 1)] * BY_CROWD[Math.clamp(crowd, 1, BY_CROWD.length) - 1] * (old ? GROWN_BACK : 1);
        int cloves = Math.max(FEWEST_CLOVES, Math.round(bredCloves(looks) * share));
        return cut ? cloves + Math.max(1, Math.round(cloves / CLOVES_PER_EXTRA)) : cloves;
    }

    /** How many times as long as the quickest it takes to fill its bulb. */
    static float fillingTime(Looks looks) {
        return FILLING_TIMES[size(looks)] * FILLING_TIMES_BY_CLOVES[form(looks)];
    }

    /** Mild garlic is a little sweet, and so is any that is roasted. */
    public static InDish inDish(Looks looks, boolean roasted) {
        int dots = DOTS[strength(looks, roasted)];
        return new InDish(dots, roasted || dots == 1 ? Optional.of(Flavor.SWEET) : Optional.empty(), roasted ? ROASTED_FLESH : FLESH);
    }

    /** Everything about a clove follows from its strain. This writes it down for recipes. */
    static void applyTo(ItemStack clove, boolean roasted) {
        Looks looks = clove.getOrDefault(Foodways.STRAIN, GarlicBlock.WILD).looks();
        int weight = weight(looks);
        clove.set(Foodways.WEIGHT, weight);
        clove.set(DataComponents.MAX_STACK_SIZE, Math.min(Item.DEFAULT_MAX_STACK_SIZE, KithPlants.MAX_STACK_WEIGHT / weight));
        clove.set(Foodways.IN_DISH, inDish(looks, roasted));
    }

    /** What a color of the skin looks like after so much roasting, from 0 to 1. */
    public static int roast(int color, float roasted) {
        return FastColor.ARGB32.lerp(roasted * ROASTED_SHARE, color, ROASTED);
    }

    /** Opaque ARGB. */
    public static int skinColor(Looks looks) {
        return SKINS[skin(looks)];
    }

    public static boolean isStreaked(Looks looks) {
        return looks.pattern() % 2 == 1;
    }

    /** Opaque ARGB. */
    public static int streakColor(Looks looks) {
        return STREAKS[skin(looks)];
    }

    /** Such as "Small cloves, 4 to a bulb, streaked white, strong". */
    static Component describe(Looks looks, boolean roasted) {
        Component skin = name("skin", SKIN_NAMES[skin(looks)]);
        return Component.translatable("garlic.kithplants", name("size", SIZE_NAMES[size(looks)]), bredCloves(looks),
                isStreaked(looks) ? Component.translatable("garlic.kithplants.streaked", skin) : skin, name("strength", STRENGTH_NAMES[strength(looks, roasted)])).withStyle(ChatFormatting.GRAY);
    }

    private static Component name(String trait, String value) {
        return Component.translatable("garlic.kithplants." + trait + "." + value);
    }
}
