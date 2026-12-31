package com.mcmodders.kithplants.thyme;

import com.mcmodders.foodways.Flavor;
import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.InDish;
import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Looks;
import com.mcmodders.foodways.breeding.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * What the numbers in {@link Looks} stand for on thyme: the form is its scent and the color is that of its leaves, which
 * its flowers go with (Benji's call). Add scents and leaves to the end, or existing varieties change.
 */
public final class ThymeLooks {

    /** Grams of one sprig. */
    public static final int WEIGHT = 5;

    private static final String[] SCENT_NAMES = {"common", "lemon", "orange", "caraway"};
    /** What each scent tastes of besides bitter. */
    private static final List<Optional<Flavor>> SECOND_FLAVORS =
            List.of(Optional.empty(), Optional.of(Flavor.SOUR), Optional.of(Flavor.SWEET), Optional.of(Flavor.SPICY));
    /** The leaves differ a little by scent too, so that a branch with another one can be told apart. */
    private static final int[] SCENT_SHADES = {0xFFFFFFFF, 0xFFFFFFC8, 0xFFFFE4C4, 0xFFC4D4C8};

    private static final String[] LEAF_NAMES = {"green", "golden", "silver"};
    private static final int[] LEAVES = {0xFF7F9C5C, 0xFFCDC95C, 0xFFBECBB6};
    private static final int[] FLOWERS = {0xFFA784C2, 0xFFD995AC, 0xFFEAE7DD};
    private static final int SILVER = 2;

    /** Thyme is a duller green than grass, whose color its green leaves still partly take. */
    private static final int GRAYISH = 0xFF96AC80;
    private static final float GRAYISH_SHARE = 0.45F;

    /** What drying turns the leaves toward. */
    private static final int DRIED = 0xFF8C7440;
    private static final float DRIED_SHARE = 0.5F;

    public static final Looks.Kinds KINDS = new Looks.Kinds(1, SCENT_NAMES.length, LEAVES.length, 1, 1);

    /** Thyme does as well anywhere, so all of it is said to suit the same climate. Otherwise sprigs wouldn't stack. */
    public static final Strain WILD = new Strain(new Climate(2, 1), Looks.WILD);

    private ThymeLooks() {
    }

    public static Looks of(ItemStack stack) {
        return stack.getOrDefault(Foodways.STRAIN, WILD).looks();
    }

    private static int scent(Looks looks) {
        return looks.form() % SCENT_NAMES.length;
    }

    private static int leaf(Looks looks) {
        return looks.color() % LEAVES.length;
    }

    /** Whether its leaves have pale edges, which are drawn rather than only colored. */
    public static boolean isEdged(Looks looks) {
        return leaf(looks) == SILVER;
    }

    /** Drying makes it a step stronger. */
    public static InDish inDish(Looks looks, boolean dried) {
        Optional<Flavor> second = SECOND_FLAVORS.get(scent(looks));
        return new InDish((second.isPresent() ? 1 : 2) + (dried ? 1 : 0), second, leafColor(looks, dried) & 0xFFFFFF);
    }

    /** Everything about a sprig follows from its strain. This writes it down for recipes. */
    static void applyTo(ItemStack stack, boolean dried) {
        stack.set(Foodways.IN_DISH, inDish(of(stack), dried));
    }

    /** Of a sprig, as opaque ARGB. */
    public static int leafColor(Looks looks, boolean dried) {
        int fresh = FastColor.ARGB32.multiply(LEAVES[leaf(looks)], SCENT_SHADES[scent(looks)]);
        return dried ? FastColor.ARGB32.lerp(DRIED_SHARE, fresh, DRIED) : fresh;
    }

    /** On the bush. Green leaves go with the grass around them, as on other plants, but are grayer. */
    public static int leafColor(Looks looks, int plants) {
        int leaves = leaf(looks) == 0 ? FastColor.ARGB32.lerp(GRAYISH_SHARE, plants, GRAYISH) : LEAVES[leaf(looks)];
        return FastColor.ARGB32.multiply(leaves, SCENT_SHADES[scent(looks)]);
    }

    public static int flowerColor(Looks looks) {
        return FLOWERS[leaf(looks)];
    }

    /** Such as "Lemon scent, golden leaves". */
    static Component describe(Looks looks) {
        return Component.translatable("thyme.kithplants", Component.translatable("thyme.kithplants.scent." + SCENT_NAMES[scent(looks)]),
                Component.translatable("thyme.kithplants.leaf." + LEAF_NAMES[leaf(looks)])).withStyle(ChatFormatting.GRAY);
    }
}
