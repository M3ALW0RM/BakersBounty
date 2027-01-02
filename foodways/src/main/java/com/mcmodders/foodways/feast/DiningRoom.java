package com.mcmodders.foodways.feast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * A box between two corners, and what the blocks in it are. A triangle item keeps it while the corners are picked and
 * after the triangle was taken down, and the hung triangle holds it otherwise.
 *
 * @param second empty while only one corner is picked
 */
public record DiningRoom(ResourceKey<Level> dimension, BlockPos first, Optional<BlockPos> second, Map<BlockPos, Mark> marks) {

    /** Blocks along either side of the floor. */
    public static final int MAX_LENGTH = 32;
    /** The floor and room to stand and hang a triangle. A lower box is made this high, so two corners of the floor are enough. */
    public static final int MIN_HEIGHT = 5;
    public static final int MAX_HEIGHT = 12;
    /** How far outside guests can come from. */
    public static final int ENTRANCE_REACH = 16;
    private static final int FLOOR_PER_SEAT = 6;
    private static final int MAX_SEATS = 24;

    /** The order of a map seen from above: north to south, then west to east. */
    public static final Comparator<BlockPos> ORDER =
            Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX);

    private static final Codec<Map<BlockPos, Mark>> MARKS_CODEC = Codec.unboundedMap(Mark.CODEC, BlockPos.CODEC.listOf())
            .xmap(DiningRoom::byPosition, DiningRoom::byMark);

    public static final Codec<DiningRoom> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(DiningRoom::dimension),
            BlockPos.CODEC.fieldOf("first").forGetter(DiningRoom::first),
            BlockPos.CODEC.optionalFieldOf("second").forGetter(DiningRoom::second),
            MARKS_CODEC.optionalFieldOf("marks", Map.of()).forGetter(DiningRoom::marks)
    ).apply(instance, DiningRoom::new));
    public static final StreamCodec<ByteBuf, DiningRoom> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public DiningRoom {
        marks = Map.copyOf(marks);
    }

    private static Map<BlockPos, Mark> byPosition(Map<Mark, List<BlockPos>> byMark) {
        Map<BlockPos, Mark> marks = new HashMap<>();
        byMark.forEach((mark, positions) -> positions.forEach(pos -> marks.put(pos, mark)));
        return marks;
    }

    private static Map<Mark, List<BlockPos>> byMark(Map<BlockPos, Mark> marks) {
        return marks.keySet().stream().sorted(ORDER).collect(Collectors.groupingBy(marks::get, TreeMap::new, Collectors.toList()));
    }

    public static DiningRoom startingAt(Level level, BlockPos corner) {
        return new DiningRoom(level.dimension(), corner.immutable(), Optional.empty(), Map.of());
    }

    public DiningRoom to(BlockPos corner) {
        return new DiningRoom(dimension, first, Optional.of(corner.immutable()), marks);
    }

    /** There is only ever one entrance. */
    public DiningRoom with(BlockPos pos, Mark mark) {
        Map<BlockPos, Mark> changed = new HashMap<>(marks);
        if (mark == Mark.ENTRANCE) {
            changed.values().remove(Mark.ENTRANCE);
        }
        if (mark == Mark.NONE) {
            changed.remove(pos);
        } else {
            changed.put(pos.immutable(), mark);
        }
        return new DiningRoom(dimension, first, second, changed);
    }

    public boolean isComplete() {
        return second.isPresent();
    }

    public BoundingBox getBox() {
        BoundingBox box = BoundingBox.fromCorners(first, second.orElse(first));
        return box.getYSpan() >= MIN_HEIGHT || !isComplete() ? box
                : new BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY() + MIN_HEIGHT - 1, box.maxZ());
    }

    public boolean contains(BlockPos pos) {
        return isComplete() && getBox().isInside(pos);
    }

    public Mark getMark(BlockPos pos) {
        return marks.getOrDefault(pos, Mark.NONE);
    }

    /** All the blocks marked as this, in the order of a map. */
    public List<BlockPos> getAll(Mark mark) {
        return marks.entrySet().stream().filter(entry -> entry.getValue() == mark).map(Map.Entry::getKey).sorted(ORDER).toList();
    }

    public Optional<BlockPos> getEntrance() {
        return getAll(Mark.ENTRANCE).stream().findFirst();
    }

    /** How many can be seated in a room of this size, whatever chairs there are. */
    public int getMaxSeats() {
        BoundingBox box = getBox();
        return Math.clamp(box.getXSpan() * box.getZSpan() / FLOOR_PER_SEAT, 1, MAX_SEATS);
    }
}
