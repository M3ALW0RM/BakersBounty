package com.mcmodders.foodways.feast;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** Finds the dining room that something is in, by the triangles that hang in loaded chunks. */
public final class DiningRooms {

    // Client and server each have their own levels, but in single player they share this
    private static final Map<Level, Set<BlockPos>> TRIANGLES = Collections.synchronizedMap(new WeakHashMap<>());

    private DiningRooms() {
    }

    static void add(Level level, BlockPos triangle) {
        TRIANGLES.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(triangle.immutable());
    }

    static void remove(Level level, BlockPos triangle) {
        TRIANGLES.getOrDefault(level, Set.of()).remove(triangle);
    }

    public static List<TriangleBlockEntity> getAll(Level level) {
        return TRIANGLES.getOrDefault(level, Set.of()).stream()
                .map(pos -> get(level, pos)).filter(Objects::nonNull).toList();
    }

    @Nullable
    public static TriangleBlockEntity get(Level level, BlockPos triangle) {
        return level.isLoaded(triangle) && level.getBlockEntity(triangle) instanceof TriangleBlockEntity found
                && found.getRoom().isPresent() ? found : null;
    }

    private static Optional<TriangleBlockEntity> find(Level level, Predicate<DiningRoom> predicate) {
        return getAll(level).stream().filter(triangle -> triangle.getRoom().filter(predicate).isPresent()).findFirst();
    }

    public static Optional<TriangleBlockEntity> at(Level level, BlockPos pos) {
        return find(level, room -> room.contains(pos));
    }

    /** The room that this could be the entrance of. Inside one, that is the one. */
    public static Optional<TriangleBlockEntity> near(Level level, BlockPos pos) {
        return at(level, pos).or(() -> getAll(level).stream()
                .filter(triangle -> triangle.getRoom().orElseThrow().getBox().inflatedBy(DiningRoom.ENTRANCE_REACH).isInside(pos))
                .min((a, b) -> Double.compare(a.getBlockPos().distSqr(pos), b.getBlockPos().distSqr(pos))));
    }

    /** Whether food can be set down here because the block under it is a table. */
    public static boolean isOnTable(Level level, BlockPos pos) {
        return find(level, room -> room.getMark(pos.below()) == Mark.TABLE).isPresent();
    }

    /** Two rooms can share a wall. */
    public static boolean overlaps(Level level, DiningRoom room) {
        BoundingBox box = room.getBox().inflatedBy(-1, 0, -1);
        return find(level, other -> other.getBox().intersects(box)).isPresent();
    }
}
