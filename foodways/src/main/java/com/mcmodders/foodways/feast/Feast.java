package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.meal.Meals;
import com.mcmodders.foodways.meal.SettingBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A feast going on: who still has to walk in, and who has finished. The guests themselves do the rest, and the meal is
 * an ordinary one at all the tables of the room.
 */
class Feast {

    /** However slow the guests are. */
    static final int MAX_TICKS = 5 * 60 * 20;
    private static final int TICKS_BETWEEN_GUESTS = 25;

    static final Codec<Feast> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("ticks").forGetter(feast -> feast.ticks),
            BlockPos.CODEC.listOf().fieldOf("waiting").forGetter(feast -> feast.waiting),
            BlockPos.CODEC.listOf().fieldOf("came").forGetter(feast -> feast.came),
            BlockPos.CODEC.listOf().fieldOf("finished").forGetter(feast -> List.copyOf(feast.finished))
    ).apply(instance, Feast::new));

    private int ticks;
    /** The chairs of those who have not appeared yet, and of those who have. */
    private final List<BlockPos> waiting;
    private final List<BlockPos> came;
    private final Set<BlockPos> finished;

    Feast(List<BlockPos> guests) {
        this(0, guests, List.of(), List.of());
    }

    private Feast(int ticks, List<BlockPos> waiting, List<BlockPos> came, List<BlockPos> finished) {
        this.ticks = ticks;
        this.waiting = new ArrayList<>(waiting);
        this.came = new ArrayList<>(came);
        this.finished = new HashSet<>(finished);
    }

    List<BlockPos> getCame() {
        return came;
    }

    /** This guest eats no more, or is gone. */
    void finish(BlockPos seat) {
        finished.add(seat);
    }

    static List<SettingBlockEntity> findFood(Level level, TriangleBlockEntity triangle) {
        return Meals.findSettings(level, triangle.getPlaces());
    }

    /** @return whether it is over */
    boolean tick(ServerLevel level, TriangleBlockEntity triangle) {
        BlockPos pos = triangle.getBlockPos();
        // Also picks the meal up again after the game was closed
        Meals.keepFeast(level, pos, triangle.getPlaces());
        if (!waiting.isEmpty() && ticks % TICKS_BETWEEN_GUESTS == 0) {
            BlockPos seat = waiting.removeFirst();
            came.add(seat);
            if (!GuestEntity.appear(level, triangle, seat)) {
                finish(seat);
            }
        }
        ticks++;
        boolean done = waiting.isEmpty() && finished.containsAll(came);
        if (ticks > MAX_TICKS || done && Meals.isFeastIdle(level, pos)) {
            Meals.endFeast(level, pos);
            return true;
        }
        return false;
    }
}
