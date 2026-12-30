package com.mcmodders.foodways.breeding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * What a plant passes on. Its harvest and its seeds both carry it.
 *
 * <p>Players breed by planting the seeds of the plants that turned out best. Nothing here is better everywhere: a plant
 * that comes to suit one climate suits its old one less.
 */
public record Strain(Climate suits, Looks looks) {

    // For each plant. In a patch of four, that is about one that does better
    private static final float BETTER_CHANCE = 0.3F;
    private static final float WORSE_CHANCE = 0.08F;
    private static final float LOOKS_CHANCE = 0.06F;

    public static final Codec<Strain> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Climate.CODEC.fieldOf("suits").forGetter(Strain::suits),
            Looks.CODEC.optionalFieldOf("looks", Looks.WILD).forGetter(Strain::looks)
    ).apply(instance, Strain::new));

    public static final StreamCodec<ByteBuf, Strain> STREAM_CODEC = StreamCodec.composite(
            Climate.STREAM_CODEC, Strain::suits,
            Looks.STREAM_CODEC, Strain::looks,
            Strain::new);

    public Strain named(String name) {
        return new Strain(suits, looks.named(name));
    }

    /**
     * What one plant from this seed turns out to be: usually the same, sometimes a step off. Where it already suits
     * the climate that never changes, so a settled field gives seeds that stack.
     *
     * @param sizes how many sizes this kind of plant has
     * @param forms how many forms
     */
    public Strain vary(RandomSource random, Climate here, int sizes, int forms) {
        return new Strain(varyClimate(random, here), varyLooks(random, sizes, forms));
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

    /** Another form, or a size up or down. That is a new variety, so it doesn't keep the name. */
    private Looks varyLooks(RandomSource random, int sizes, int forms) {
        if (random.nextFloat() >= LOOKS_CHANCE) {
            return looks;
        }
        int size = looks.size();
        int form = looks.form();
        if (random.nextBoolean()) {
            size += size == 0 || size < sizes - 1 && random.nextBoolean() ? 1 : -1;
        } else {
            form = (form + 1 + random.nextInt(forms - 1)) % forms;
        }
        return new Looks(size, form, "");
    }
}
