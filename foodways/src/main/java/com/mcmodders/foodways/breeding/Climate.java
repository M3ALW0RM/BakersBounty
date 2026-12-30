package com.mcmodders.foodways.breeding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * What it is like in a biome, for plants: the temperature and downfall every biome has, in steps coarse enough that a
 * step can be bred in one generation and that seeds still stack. Works with biomes from any mod.
 *
 * @param warmth   from 0, freezing, to {@link #MAX_WARMTH}, hot
 * @param moisture from 0, dry, to {@link #MAX_MOISTURE}, wet
 */
public record Climate(int warmth, int moisture) {

    // The lowest biome number of each step after the first. Snowy plains 0.0, taiga 0.25, forest 0.7, jungle 0.95, savanna 2.0
    private static final float[] WARMTH_STEPS = {0.15F, 0.4F, 0.9F, 1.5F};
    // Savanna 0.0, plains 0.4, forest and taiga 0.8
    private static final float[] MOISTURE_STEPS = {0.3F, 0.7F};

    public static final int MAX_WARMTH = WARMTH_STEPS.length;
    public static final int MAX_MOISTURE = MOISTURE_STEPS.length;

    public static final Codec<Climate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, MAX_WARMTH).fieldOf("warmth").forGetter(Climate::warmth),
            Codec.intRange(0, MAX_MOISTURE).fieldOf("moisture").forGetter(Climate::moisture)
    ).apply(instance, Climate::new));

    public static final StreamCodec<ByteBuf, Climate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Climate::warmth,
            ByteBufCodecs.VAR_INT, Climate::moisture,
            Climate::new);

    public static Climate of(Biome biome) {
        return new Climate(step(biome.getBaseTemperature(), WARMTH_STEPS),
                step(biome.getModifiedClimateSettings().downfall(), MOISTURE_STEPS));
    }

    private static int step(float value, float[] steps) {
        int step = 0;
        while (step < steps.length && value >= steps[step]) {
            step++;
        }
        return step;
    }

    /** How many steps lie between the two, 0 if they are the same. */
    public int distance(Climate other) {
        return Math.abs(warmth - other.warmth) + Math.abs(moisture - other.moisture);
    }

    /** One step warmer or colder. The same climate if there is no further step. */
    Climate warmer(int steps) {
        return new Climate(Mth.clamp(warmth + steps, 0, MAX_WARMTH), moisture);
    }

    Climate wetter(int steps) {
        return new Climate(warmth, Mth.clamp(moisture + steps, 0, MAX_MOISTURE));
    }

    /** Such as "hot, dry". */
    public Component describe() {
        return Component.translatable("climate.foodways", Component.translatable("climate.foodways.warmth." + warmth),
                Component.translatable("climate.foodways.moisture." + moisture));
    }
}
