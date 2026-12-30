package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What one ingredient brings to a dish in place of what its kind usually does, such as a chili that was bred to be mild
 * and golden.
 *
 * @param dots  of its main flavor, or 0 if it doesn't have it
 * @param color of the bits of it in the dish, as RGB
 */
public record InDish(int dots, int color) {

    public static final int MAX_DOTS = 4;

    public static final Codec<InDish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, MAX_DOTS).fieldOf("dots").forGetter(InDish::dots),
            Codec.INT.fieldOf("color").forGetter(InDish::color)
    ).apply(instance, InDish::new));

    public static final StreamCodec<ByteBuf, InDish> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InDish::dots,
            ByteBufCodecs.INT, InDish::color,
            InDish::new);
}
