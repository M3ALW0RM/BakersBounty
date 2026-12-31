package com.mcmodders.foodways.breeding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/**
 * What the harvest of a plant is like, and what its breeder called it. It has nothing to do with how well the plant
 * does. What the numbers stand for is up to each plant, and 0 is the wild one.
 *
 * @param size    a step at a time, from 0
 * @param taste   a step at a time, from 0
 * @param pattern on top of the color
 * @param name    what the seeds or the harvest were renamed to, or empty
 */
public record Looks(int size, int form, int color, int taste, int pattern, String name) {

    private static final int MAX_NAME_LENGTH = 50;

    public static final Looks WILD = new Looks(0, 0, 0, 0, 0, "");

    /**
     * How many of each there are for a kind of plant.
     *
     * @param strengths see {@link Strain#strength}
     */
    public record Kinds(int sizes, int forms, int colors, int tastes, int patterns, int strengths) {

        public Kinds(int sizes, int forms, int colors, int tastes, int patterns) {
            this(sizes, forms, colors, tastes, patterns, 1);
        }
    }

    public static final Codec<Looks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("size", 0).forGetter(Looks::size),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("form", 0).forGetter(Looks::form),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("color", 0).forGetter(Looks::color),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("taste", 0).forGetter(Looks::taste),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("pattern", 0).forGetter(Looks::pattern),
            Codec.string(0, MAX_NAME_LENGTH).optionalFieldOf("name", "").forGetter(Looks::name)
    ).apply(instance, Looks::new));

    public static final StreamCodec<ByteBuf, Looks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Looks::size,
            ByteBufCodecs.VAR_INT, Looks::form,
            ByteBufCodecs.VAR_INT, Looks::color,
            ByteBufCodecs.VAR_INT, Looks::taste,
            ByteBufCodecs.VAR_INT, Looks::pattern,
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Looks::name,
            Looks::new);

    public Looks named(String name) {
        return new Looks(size, form, color, taste, pattern, name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name);
    }
}
