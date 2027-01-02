package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.breeding.Strain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One branch of a tree. A graft keeps being what it was on the tree it was cut from.
 *
 * @param growth from 0, a stub, to {@link TreeShape#GROWN_BRANCH}
 * @param fruit  one of the stages below
 * @param proven for a graft, whether it has had ripe fruit, here or where it is from. The tree knows that for its own branches
 * @param fed    whether beans at the foot of the tree helped with the fruit it has now
 */
public record Branch(TreeKind kind, Strain strain, boolean grafted, int growth, int fruit, boolean proven, boolean fed) {

    public static final int BARE = 0;
    public static final int IN_FLOWER = 1;
    public static final int UNRIPE = 2;
    public static final int RIPE = 3;

    public static final Codec<Branch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            TreeKind.CODEC.fieldOf("kind").forGetter(Branch::kind),
            Strain.CODEC.fieldOf("strain").forGetter(Branch::strain),
            Codec.BOOL.optionalFieldOf("grafted", false).forGetter(Branch::grafted),
            Codec.intRange(0, TreeShape.GROWN_BRANCH).fieldOf("growth").forGetter(Branch::growth),
            Codec.intRange(BARE, RIPE).optionalFieldOf("fruit", BARE).forGetter(Branch::fruit),
            Codec.BOOL.optionalFieldOf("proven", true).forGetter(Branch::proven),
            Codec.BOOL.optionalFieldOf("fed", false).forGetter(Branch::fed)
    ).apply(instance, Branch::new));

    /** One that the tree grows itself. */
    static Branch own(TreeKind kind, Strain strain, int growth) {
        return new Branch(kind, strain, false, growth, BARE, true, false);
    }

    static Branch graft(TreeKind kind, Strain strain, boolean proven) {
        return new Branch(kind, strain, true, 1, BARE, proven, false);
    }

    /** What decides when it flowers, so all branches that a tree grows itself do so together. */
    record Variety(TreeKind kind, Strain strain) {
    }

    Variety variety() {
        return new Variety(kind, strain);
    }

    public boolean isStub() {
        return growth == 0;
    }

    public boolean isGrown() {
        return growth == TreeShape.GROWN_BRANCH;
    }

    public boolean isRipe() {
        return isGrown() && fruit == RIPE;
    }

    /** One step longer. When it flowers and bears goes by its variety. */
    Branch grow() {
        return isGrown() ? this : new Branch(kind, strain, grafted, growth + 1, BARE, proven, false);
    }

    Branch withFruit(int stage) {
        return new Branch(kind, strain, grafted, growth, stage, proven || stage == RIPE, fed);
    }

    /** It flowers, and keeps what beans do for it until its fruit is gone. */
    Branch flower(boolean beans) {
        return new Branch(kind, strain, grafted, growth, IN_FLOWER, proven, beans);
    }

    /** @param off how many steps the climate is off for the trunk */
    public int countFruits(int off) {
        return TreeLooks.fruits(strain, Math.max(0, off - (fed ? 1 : 0)));
    }
}
