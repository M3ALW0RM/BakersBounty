package com.mcmodders.foodways;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * What one ingredient brings to a dish in place of what its kind usually does, such as a chili that was bred to be mild
 * and golden.
 *
 * @param dots         of its main flavor, or 0 if it doesn't have it
 * @param secondFlavor one that others of its kind don't have, which counts for one dot
 * @param color        of the bits of it in the dish, as RGB
 * @param called       translation key of its name in a dish, if that isn't the name of its kind, such as a bean that is a chickpea
 */
public record InDish(int dots, Optional<Flavor> secondFlavor, int color, Optional<String> called) {

    public static final int MAX_DOTS = 4;

    public static final Codec<InDish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, MAX_DOTS).fieldOf("dots").forGetter(InDish::dots),
            Flavor.CODEC.optionalFieldOf("second_flavor").forGetter(InDish::secondFlavor),
            Codec.INT.fieldOf("color").forGetter(InDish::color),
            Codec.STRING.optionalFieldOf("called").forGetter(InDish::called)
    ).apply(instance, InDish::new));

    public static final StreamCodec<ByteBuf, InDish> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, InDish::dots,
            ByteBufCodecs.optional(Flavor.STREAM_CODEC), InDish::secondFlavor,
            ByteBufCodecs.INT, InDish::color,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), InDish::called,
            InDish::new);

    public InDish(int dots, Optional<Flavor> secondFlavor, int color) {
        this(dots, secondFlavor, color, Optional.empty());
    }
}
