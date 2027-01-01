package com.mcmodders.kithplants.tree;

import com.mcmodders.foodways.breeding.Strain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One branch of a tree. A graft keeps being what it was on the tree it was cut from.
 *
 * @param growth from 0, a stub, to {@link TreeShape#GROWN_BRANCH}
 * @param fruit  one of the stages below
 */
public record Branch(TreeKind kind, Strain strain, boolean grafted, int growth, int fruit) {

    public static final int BARE = 0;
    public static final int IN_FLOWER = 1;
    public static final int UNRIPE = 2;
    public static final int RIPE = 3;

    public static final Codec<Branch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            TreeKind.CODEC.fieldOf("kind").forGetter(Branch::kind),
            Strain.CODEC.fieldOf("strain").forGetter(Branch::strain),
            Codec.BOOL.optionalFieldOf("grafted", false).forGetter(Branch::grafted),
            Codec.intRange(0, TreeShape.GROWN_BRANCH).fieldOf("growth").forGetter(Branch::growth),
            Codec.intRange(BARE, RIPE).optionalFieldOf("fruit", BARE).forGetter(Branch::fruit)
    ).apply(instance, Branch::new));

    /** One that the tree grows itself. */
    static Branch own(TreeKind kind, Strain strain, int growth) {
        return new Branch(kind, strain, false, growth, BARE);
    }

    static Branch graft(TreeKind kind, Strain strain) {
        return new Branch(kind, strain, true, 1, BARE);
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
        return isGrown() ? this : new Branch(kind, strain, grafted, growth + 1, BARE);
    }

    Branch withFruit(int stage) {
        return new Branch(kind, strain, grafted, growth, stage);
    }
}
