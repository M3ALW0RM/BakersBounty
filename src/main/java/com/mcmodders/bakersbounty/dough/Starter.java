package com.mcmodders.bakersbounty.dough;

import com.mcmodders.foodways.SlowClock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

import java.util.Locale;

/**
 * Flour and water that catch wild yeast. All of it is counted in ticks, which only pass while the bowl stands on a
 * block. It never dies: without flour it goes quiet, and flour wakes it up.
 *
 * @param catching until it bubbles for the first time
 * @param amount   how much there is, as the time it took to grow
 * @param growing  whether there is flour left in it to grow on
 * @param awake    until it goes quiet
 */
public record Starter(int catching, int amount, boolean growing, int awake) {

    public static final int DAY = SlowClock.DAY;
    /** Enough for as much dough as fits on a block, one for each ball. */
    public static final int MAX_PORTIONS = 4;
    public static final int PORTION_TICKS = 60 * 20;
    private static final int FULL = MAX_PORTIONS * PORTION_TICKS;
    private static final int AWAKE_TICKS = 3 * DAY;

    public static final Starter MIXED = new Starter(DAY, 0, false, 0);
    public static final Starter READY = new Starter(0, FULL, false, AWAKE_TICKS);

    public static final Codec<Starter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("catching").forGetter(Starter::catching),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("amount").forGetter(Starter::amount),
            Codec.BOOL.fieldOf("growing").forGetter(Starter::growing),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("awake").forGetter(Starter::awake)
    ).apply(instance, Starter::new));
    public static final StreamCodec<ByteBuf, Starter> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Starter::catching,
            ByteBufCodecs.VAR_INT, Starter::amount,
            ByteBufCodecs.BOOL, Starter::growing,
            ByteBufCodecs.VAR_INT, Starter::awake,
            Starter::new);

    public enum Stage { MIXED, FIRST_BUBBLES, GROWING, HUNGRY, FULL, QUIET }

    public Stage getStage() {
        if (catching > 0) {
            return catching > DAY / 2 ? Stage.MIXED : Stage.FIRST_BUBBLES;
        }
        return awake == 0 ? Stage.QUIET : growing ? Stage.GROWING : amount >= FULL ? Stage.FULL : Stage.HUNGRY;
    }

    public int getPortions() {
        return amount / PORTION_TICKS;
    }

    /** How full the bowl is, from 0 to 1. */
    public float getFullness() {
        return (float) amount / FULL;
    }

    public Starter after(int ticks) {
        if (catching > 0) {
            return catching > ticks ? new Starter(catching - ticks, amount, growing, awake) : READY;
        }
        if (awake <= ticks) {
            return awake == 0 ? this : new Starter(0, 0, false, 0);
        }
        int grown = growing ? Math.min(amount + ticks, FULL) : amount;
        return new Starter(0, grown, growing && grown < FULL, awake - ticks);
    }

    /** Whether flour does anything for it now. A full one can be fed from a day after the last time. */
    public boolean canFeed() {
        Stage stage = getStage();
        return stage == Stage.QUIET || stage == Stage.HUNGRY
                || (stage == Stage.FULL || stage == Stage.GROWING) && awake <= AWAKE_TICKS - DAY;
    }

    public Starter feed() {
        return new Starter(0, amount, amount < FULL, AWAKE_TICKS);
    }

    public Starter take(int portions) {
        return new Starter(catching, amount - portions * PORTION_TICKS, growing, awake);
    }

    /** What it is doing, such as "Growing | Starter 2/4". */
    public Component describe() {
        return Component.translatable("starter.bakersbounty." + getStage().name().toLowerCase(Locale.ROOT),
                getPortions(), MAX_PORTIONS);
    }
}
