package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** What the beater can say that a block of a dining room is. None takes a mark away again. */
public enum Mark implements StringRepresentable {
    CHAIR(0x7FD46B),
    TABLE(0xE8B65A),
    GIFT_TABLE(0xE58AC0),
    /** The floor that guests walk in over, in the room or near it. */
    ENTRANCE(0x6BB8E8),
    NONE(0xB8B8B8);

    public static final Codec<Mark> CODEC = StringRepresentable.fromEnum(Mark::values);
    public static final StreamCodec<ByteBuf, Mark> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(Mark::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Mark::ordinal);

    private final int color;

    Mark(int color) {
        this.color = color;
    }

    public int getColor() {
        return color;
    }

    public Component getName() {
        return Component.translatable("mark.foodways." + getSerializedName()).withColor(color);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
