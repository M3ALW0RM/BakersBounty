package com.mcmodders.kithplants.garlic;

import com.mcmodders.foodways.breeding.Climate;
import com.mcmodders.foodways.breeding.Strain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * One garlic plant of up to three in a block. A clove grows into a copy of the bulb it came from. A ripe plant that is
 * left standing flowers and sets seed, and only a plant from seed can turn out different.
 *
 * @param planted what the clove or seed was
 * @param sown    whether it was a seed
 * @param crowd   the most plants there were in the block while its bulb was growing, itself included
 * @param tugs    how often it was pulled at without coming out
 */
public record GarlicPlant(Strain strain, Strain planted, boolean sown, int age, int crowd, int tugs) {

    /** When a seed shows what it turned out to be. */
    private static final int TELLING = 2;
    /** From here on the bulb fills out. */
    private static final int FILLING = 3;
    /** The leaves turn yellow, and the bulb can be pulled up. */
    public static final int RIPE = 5;
    public static final int IN_BUD = 6;
    public static final int IN_FLOWER = 7;
    public static final int IN_SEED = 8;

    /** Pulls it takes to get one out of the ground. */
    private static final int TUGS = 3;
    /** In one head. */
    public static final int SEEDS = 4;

    public static final Codec<GarlicPlant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Strain.CODEC.fieldOf("strain").forGetter(GarlicPlant::strain),
            Strain.CODEC.fieldOf("planted").forGetter(GarlicPlant::planted),
            Codec.BOOL.optionalFieldOf("sown", false).forGetter(GarlicPlant::sown),
            Codec.intRange(0, IN_SEED).fieldOf("age").forGetter(GarlicPlant::age),
            Codec.intRange(1, GarlicBlockEntity.SPOTS).fieldOf("crowd").forGetter(GarlicPlant::crowd),
            Codec.intRange(0, TUGS).optionalFieldOf("tugs", 0).forGetter(GarlicPlant::tugs)
    ).apply(instance, GarlicPlant::new));

    static GarlicPlant plant(Strain strain, boolean sown) {
        return new GarlicPlant(strain, strain, sown, 0, 1, 0);
    }

    static GarlicPlant wild(int age, int crowd) {
        return new GarlicPlant(GarlicBlock.WILD, GarlicBlock.WILD, false, age, crowd, 0);
    }

    public boolean isRipe() {
        return age >= RIPE;
    }

    boolean canGrow() {
        return age < IN_SEED;
    }

    GarlicPlant grow(RandomSource random, Climate here) {
        Strain grown = sown && age + 1 == TELLING ? strain.vary(random, here, GarlicLooks.KINDS) : strain;
        return new GarlicPlant(grown, planted, sown, age + 1, crowd, tugs);
    }

    /** How many times as long as the quickest it takes for its next step. */
    float growingTime() {
        return age >= FILLING && age < RIPE ? GarlicLooks.fillingTime(strain.looks()) : 1;
    }

    /** With this many in the block. Room that comes free later doesn't help, and a ripe bulb is finished. */
    GarlicPlant crowded(int plants) {
        return isRipe() || plants <= crowd ? this : new GarlicPlant(strain, planted, sown, age, plants, tugs);
    }

    boolean comesOut() {
        return tugs + 1 >= TUGS;
    }

    GarlicPlant tug() {
        return new GarlicPlant(strain, planted, sown, age, crowd, tugs + 1);
    }

    /** In its bulb, once it is ripe. */
    public int cloves(Climate here) {
        return GarlicLooks.cloves(strain.looks(), strain.suits().distance(here), crowd);
    }

    /**
     * Before it is ripe it gives back what was planted. Otherwise players could dig plants from seed up to read what they
     * became and try again, without waiting for a bulb.
     */
    ItemStack getMain(Climate here) {
        return isRipe() ? GarlicBulbItem.of(strain, cloves(here)) : GarlicPlantingItem.of(planted, sown, 1);
    }

    List<ItemStack> getDrops(Climate here) {
        return age == IN_SEED ? List.of(getMain(here), GarlicPlantingItem.of(strain, true, SEEDS)) : List.of(getMain(here));
    }
}
