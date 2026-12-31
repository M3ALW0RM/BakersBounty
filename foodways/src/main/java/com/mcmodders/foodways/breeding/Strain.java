package com.mcmodders.foodways.breeding;

import com.mcmodders.foodways.Foodways;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * What a plant passes on. Its harvest and its seeds both carry it.
 *
 * <p>Players breed by planting the seeds of the plants that turned out best. Nothing here is better everywhere: a plant
 * that comes to suit one climate suits its old one less.
 *
 * @param strength of a trunk, a step at a time from 0. Always 0 for plants that have none
 */
public record Strain(Climate suits, Looks looks, int strength) {

    // For each plant. In a patch of four, that is about one that does better
    private static final float BETTER_CHANCE = 0.3F;
    private static final float WORSE_CHANCE = 0.08F;
    // These change by themselves, in any climate
    private static final float SIZE_CHANCE = 0.06F;
    private static final float FORM_CHANCE = 0.06F;
    private static final float COLOR_CHANCE = 0.06F;
    private static final float TASTE_CHANCE = 0.06F;
    private static final float PATTERN_CHANCE = 0.06F;
    private static final float STRENGTH_CHANCE = 0.06F;

    public static final Codec<Strain> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Climate.CODEC.fieldOf("suits").forGetter(Strain::suits),
            Looks.CODEC.optionalFieldOf("looks", Looks.WILD).forGetter(Strain::looks),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("strength", 0).forGetter(Strain::strength)
    ).apply(instance, Strain::new));

    public static final StreamCodec<ByteBuf, Strain> STREAM_CODEC = StreamCodec.composite(
            Climate.STREAM_CODEC, Strain::suits,
            Looks.STREAM_CODEC, Strain::looks,
            ByteBufCodecs.VAR_INT, Strain::strength,
            Strain::new);

    public Strain(Climate suits, Looks looks) {
        this(suits, looks, 0);
    }

    /** The strain of a harvest or seeds, by the name they were given on an anvil if they were. Null if they have none. */
    @Nullable
    public static Strain of(ItemStack stack) {
        Strain strain = stack.get(Foodways.STRAIN);
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return strain == null || name == null ? strain : strain.named(name.getString());
    }

    public Strain named(String name) {
        return new Strain(suits, looks.named(name), strength);
    }

    /**
     * What one plant from this seed turns out to be: usually the same, sometimes a step off. Where it already suits
     * the climate that never changes, so most seeds of a settled field stack.
     *
     * @param kinds what there is of this kind of plant
     */
    public Strain vary(RandomSource random, Climate here, Looks.Kinds kinds) {
        Climate climate = varyClimate(random, here);
        Looks varied = varyLooks(random, kinds);
        if (kinds.strengths() > 1 && random.nextFloat() < STRENGTH_CHANCE) {
            return new Strain(climate, varied.named(""), step(random, strength, kinds.strengths()));
        }
        return new Strain(climate, varied, strength);
    }

    /**
     * What an odd branch turns out to be: either its form or its color is another. For plants that are grown from cuttings,
     * where that is the only way to something new.
     */
    public Strain sport(RandomSource random, Looks.Kinds kinds) {
        boolean byForm = random.nextBoolean();
        return new Strain(suits, new Looks(looks.size(), byForm ? other(random, looks.form(), kinds.forms()) : looks.form(),
                byForm ? looks.color() : other(random, looks.color(), kinds.colors()), looks.taste(), looks.pattern(), ""), strength);
    }

    private Climate varyClimate(RandomSource random, Climate here) {
        float roll = random.nextFloat();
        int distance = suits.distance(here);
        if (distance == 0 || roll >= BETTER_CHANCE + WORSE_CHANCE) {
            return suits;
        }
        boolean better = roll < BETTER_CHANCE;
        List<Climate> options = new ArrayList<>();
        for (int step = -1; step <= 1; step += 2) {
            for (Climate option : List.of(suits.warmer(step), suits.wetter(step))) {
                int change = option.distance(here) - distance;
                if (better ? change < 0 : change > 0) {
                    options.add(option);
                }
            }
        }
        return options.isEmpty() ? suits : options.get(random.nextInt(options.size()));
    }

    /** Any of these can change by itself. The result is a new variety, so it doesn't keep the name. */
    private Looks varyLooks(RandomSource random, Looks.Kinds kinds) {
        int size = looks.size();
        int form = looks.form();
        int color = looks.color();
        int taste = looks.taste();
        int pattern = looks.pattern();
        if (random.nextFloat() < SIZE_CHANCE) {
            size = step(random, size, kinds.sizes());
        }
        if (random.nextFloat() < FORM_CHANCE) {
            form = other(random, form, kinds.forms());
        }
        if (random.nextFloat() < COLOR_CHANCE) {
            color = other(random, color, kinds.colors());
        }
        if (random.nextFloat() < TASTE_CHANCE) {
            taste = step(random, taste, kinds.tastes());
        }
        if (random.nextFloat() < PATTERN_CHANCE) {
            pattern = other(random, pattern, kinds.patterns());
        }
        Looks varied = new Looks(size, form, color, taste, pattern, "");
        return varied.equals(looks.named("")) ? looks : varied;
    }

    /** One up or down. */
    private static int step(RandomSource random, int from, int count) {
        if (count < 2) {
            return from;
        }
        return from == 0 || from < count - 1 && random.nextBoolean() ? from + 1 : from - 1;
    }

    private static int other(RandomSource random, int from, int count) {
        return count < 2 ? from : (from + 1 + random.nextInt(count - 1)) % count;
    }
}
