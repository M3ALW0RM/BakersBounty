package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * One garlic plant of up to three in a block. A clove grows into a copy of the bulb it came from. A ripe plant that is
 * left standing flowers and sets seed, and only a plant from seed can turn out different.
 * <p>The scape is its flower stalk. Cutting that off while the bulb still grows makes a fuller bulb, but then the plant
 * doesn't flower. A plant that is never pulled up dies back and sprouts again from its own bulb, with a new scape and a
 * smaller bulb every time.
 *
 * @param planted what the clove or seed was
 * @param sown    whether it was a seed
 * @param crowd   the most plants there were in the block while its bulb was growing, itself included
 * @param tugs    how often it was pulled at without coming out
 * @param cutAt   its age when its scape was cut off, or 0
 * @param old     whether it has died back before
 * @param fed     whether beans helped while its bulb was growing
 */
public record GarlicPlant(Strain strain, Strain planted, boolean sown, int age, int crowd, int tugs, int cutAt, boolean old, boolean fed) {

    /** When a seed shows what it turned out to be. */
    private static final int TELLING = 2;
    /** From here on the bulb fills out. */
    private static final int FILLING = 3;
    /** Its scape is up and curled. */
    public static final int IN_SCAPE = 4;
    /** The leaves turn yellow, the scape straightens, and the bulb can be pulled up. */
    public static final int RIPE = 5;
    public static final int IN_BUD = 6;
    public static final int IN_FLOWER = 7;
    public static final int IN_SEED = 8;
    /** Next it sprouts again. */
    public static final int WITHERED = 9;

    /** How many times as long as the quickest it stands finished, and then withered, so that there is time to pull it up. */
    private static final float STANDING_TIME = 2;

    /** Pulls it takes to get one out of the ground. */
    private static final int TUGS = 3;
    /** In one head. */
    public static final int SEEDS = 4;

    public static final Codec<GarlicPlant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Strain.CODEC.fieldOf("strain").forGetter(GarlicPlant::strain),
            Strain.CODEC.fieldOf("planted").forGetter(GarlicPlant::planted),
            Codec.BOOL.optionalFieldOf("sown", false).forGetter(GarlicPlant::sown),
            Codec.intRange(0, WITHERED).fieldOf("age").forGetter(GarlicPlant::age),
            Codec.intRange(1, GarlicBlockEntity.SPOTS).fieldOf("crowd").forGetter(GarlicPlant::crowd),
            Codec.intRange(0, TUGS).optionalFieldOf("tugs", 0).forGetter(GarlicPlant::tugs),
            Codec.intRange(0, WITHERED).optionalFieldOf("cut_at", 0).forGetter(GarlicPlant::cutAt),
            Codec.BOOL.optionalFieldOf("old", false).forGetter(GarlicPlant::old),
            Codec.BOOL.optionalFieldOf("fed", false).forGetter(GarlicPlant::fed)
    ).apply(instance, GarlicPlant::new));

    static GarlicPlant plant(Strain strain, boolean sown) {
        return new GarlicPlant(strain, strain, sown, 0, 1, 0, 0, false, false);
    }

    static GarlicPlant wild(int age, int crowd) {
        return new GarlicPlant(GarlicBlock.WILD, GarlicBlock.WILD, false, age, crowd, 0, 0, false, false);
    }

    public boolean isRipe() {
        return age >= RIPE;
    }

    public boolean isCut() {
        return cutAt > 0;
    }

    /** It has nothing more to give, and dies back unless it is pulled up. */
    boolean isFinished() {
        return age >= (isCut() ? RIPE : IN_SEED);
    }

    /** @param beans whether there are any that feed it */
    GarlicPlant grow(RandomSource random, Climate here, boolean beans) {
        if (age == WITHERED) {
            // From its own cloves, so it is no longer what was sown
            return new GarlicPlant(strain, strain, false, 0, 1, 0, 0, true, beans);
        }
        Strain grown = sown && age + 1 == TELLING ? strain.vary(random, here, GarlicLooks.KINDS) : strain;
        return new GarlicPlant(grown, planted, sown, isFinished() ? WITHERED : age + 1, crowd, tugs, cutAt, old, fed || beans && !isRipe());
    }

    /** How many times as long as the quickest it takes for its next step. */
    float growingTime() {
        return isFinished() ? STANDING_TIME : age >= FILLING && age < RIPE ? GarlicLooks.fillingTime(strain.looks()) : 1;
    }

    /** With this many in the block. Room that comes free later doesn't help, and a ripe bulb is finished. */
    GarlicPlant crowded(int plants) {
        return isRipe() || plants <= crowd ? this : new GarlicPlant(strain, planted, sown, age, plants, tugs, cutAt, old, fed);
    }

    boolean comesOut() {
        return tugs + 1 >= TUGS;
    }

    GarlicPlant tug() {
        return new GarlicPlant(strain, planted, sown, age, crowd, tugs + 1, cutAt, old, fed);
    }

    /** Until it flowers, the scape is tender enough to cook. */
    public boolean canCut() {
        return age >= IN_SCAPE && age < IN_FLOWER && !isCut();
    }

    GarlicPlant withoutScape() {
        return new GarlicPlant(strain, planted, sown, age, crowd, tugs, age, old, fed);
    }

    /** How many steps the climate is off from what it likes, or one less if beans helped. */
    int stepsOff(Climate here) {
        return Math.max(0, strain.suits().distance(here) - (fed ? 1 : 0));
    }

    /** In its bulb, once it is ripe. A bulb that was already finished gained nothing from losing the scape. */
    public int cloves(Climate here) {
        return GarlicLooks.cloves(strain.looks(), stepsOff(here), crowd, cutAt == IN_SCAPE, old);
    }

    /**
     * Before it is ripe it gives back what was planted. Otherwise players could dig plants from seed up to read what they
     * became and try again, without waiting for a bulb.
     */
    ItemStack getMain(Climate here) {
        return isRipe() ? GarlicBulbItem.of(strain, cloves(here)) : GarlicPlantingItem.of(planted, sown, 1);
    }

    List<ItemStack> getDrops(Climate here) {
        List<ItemStack> drops = new ArrayList<>(List.of(getMain(here)));
        if (canCut()) {
            drops.add(new ItemStack(KithPlants.GARLIC_SCAPE.get()));
        } else if (age >= IN_SEED && !isCut()) {
            drops.add(GarlicPlantingItem.of(strain, true, SEEDS));
        }
        return drops;
    }
}
