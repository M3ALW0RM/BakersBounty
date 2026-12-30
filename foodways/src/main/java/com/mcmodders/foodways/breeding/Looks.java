package com.mcmodders.foodways.breeding;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/**
 * How the harvest of a plant looks, and what its breeder called it. It changes nothing else. What the numbers stand
 * for is up to each plant, and 0 is the wild one.
 *
 * @param size a step at a time, from 0
 * @param name what the seeds or the harvest were renamed to, or empty
 */
public record Looks(int size, int form, String name) {

    private static final int MAX_NAME_LENGTH = 50;

    public static final Looks WILD = new Looks(0, 0, "");

    public static final Codec<Looks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("size", 0).forGetter(Looks::size),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("form", 0).forGetter(Looks::form),
            Codec.string(0, MAX_NAME_LENGTH).optionalFieldOf("name", "").forGetter(Looks::name)
    ).apply(instance, Looks::new));

    public static final StreamCodec<ByteBuf, Looks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Looks::size,
            ByteBufCodecs.VAR_INT, Looks::form,
            ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), Looks::name,
            Looks::new);

    public Looks named(String name) {
        return new Looks(size, form, name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name);
    }
}
