package com.mcmodders.kithplants.bean;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** What is in a bean bag: every kind once, with how many there are. All of it is sent whenever it changes, so both have a limit. */
public record BagContents(List<Kind> kinds) implements TooltipComponent {

    public static final int MAX_BEANS = 256;
    public static final int MAX_KINDS = 64;

    public record Kind(Bean bean, int count) {

        private static final Codec<Kind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Bean.CODEC.fieldOf("bean").forGetter(Kind::bean),
                ExtraCodecs.intRange(1, MAX_BEANS).fieldOf("count").forGetter(Kind::count)
        ).apply(instance, Kind::new));

        private static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                Bean.STREAM_CODEC, Kind::bean,
                ByteBufCodecs.VAR_INT, Kind::count,
                Kind::new);

        public ItemStack toStack() {
            return BeanItem.of(bean, count);
        }
    }

    public static final BagContents EMPTY = new BagContents(List.of());

    public static final Codec<BagContents> CODEC = Kind.CODEC.listOf(0, MAX_KINDS).xmap(BagContents::new, BagContents::kinds);
    public static final StreamCodec<ByteBuf, BagContents> STREAM_CODEC =
            Kind.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_KINDS)).map(BagContents::new, BagContents::kinds);

    public boolean isEmpty() {
        return kinds.isEmpty();
    }

    public int getTotal() {
        return kinds.stream().mapToInt(Kind::count).sum();
    }

    /** How many of these still fit. */
    int getRoomFor(Bean bean) {
        return kinds.size() < MAX_KINDS || kinds.stream().anyMatch(kind -> kind.bean.equals(bean)) ? MAX_BEANS - getTotal() : 0;
    }

    /** With more of this kind, or fewer if it is below 0. */
    BagContents with(Bean bean, int count) {
        List<Kind> changed = new ArrayList<>();
        boolean found = false;
        for (Kind kind : kinds) {
            if (!kind.bean.equals(bean)) {
                changed.add(kind);
                continue;
            }
            found = true;
            if (kind.count + count > 0) {
                changed.add(new Kind(bean, kind.count + count));
            }
        }
        if (!found && count > 0) {
            changed.add(new Kind(bean, count));
        }
        return new BagContents(List.copyOf(changed));
    }

    /**
     * One bean by chance, or null if there is none like that. The same bag always gives the same one, so that the client
     * knows it ahead of time. It is another one as soon as that is taken out.
     */
    @Nullable
    Bean draw(Predicate<Bean> which) {
        List<Kind> some = kinds.stream().filter(kind -> which.test(kind.bean)).toList();
        int total = some.stream().mapToInt(Kind::count).sum();
        if (total == 0) {
            return null;
        }
        int left = RandomSource.create(hashCode()).nextInt(total);
        for (Kind kind : some) {
            left -= kind.count;
            if (left < 0) {
                return kind.bean;
            }
        }
        return null;
    }
}
