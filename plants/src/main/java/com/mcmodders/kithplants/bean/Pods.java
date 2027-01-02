package com.mcmodders.kithplants.bean;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What hangs on one block of a bean plant. Each block is picked by itself.
 *
 * @param stage one of those below
 * @param count settled when it flowers
 */
public record Pods(int stage, int count) {

    public static final int NONE = 0;
    public static final int FLOWERS = 1;
    public static final int YOUNG = 2;
    /** From here on they can be picked green, until they are dry. */
    public static final int GREEN = 3;
    /** Steps that takes, which is about one day. */
    private static final int DRYING = 6;
    public static final int DRY = GREEN + DRYING;

    public static final Pods EMPTY = new Pods(NONE, 0);

    public static final Codec<Pods> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(NONE, DRY).fieldOf("stage").forGetter(Pods::stage),
            Codec.intRange(0, BeanLooks.MOST_PODS).fieldOf("count").forGetter(Pods::count)
    ).apply(instance, Pods::new));

    Pods next() {
        return new Pods(Math.min(stage + 1, DRY), count);
    }

    public boolean isEmpty() {
        return stage == NONE;
    }

    public boolean isGreen() {
        return stage >= GREEN && stage < DRY;
    }

    public boolean isDry() {
        return stage == DRY;
    }

    public boolean canPick() {
        return stage >= GREEN;
    }

    /** From 0, just grown, to 1, dry. */
    public float getDryness() {
        return Math.clamp((float) (stage - GREEN) / DRYING, 0, 1);
    }
}
