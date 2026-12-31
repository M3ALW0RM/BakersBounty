package com.mcmodders.foodways;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** How much time has passed for things that are left standing. Nights slept through count, and so does being far away. */
public class SlowClock {

    /** Ticks in a day. */
    public static final int DAY = 24000;

    private static final int UNSET = -1;

    private long gameTime = UNSET;
    private long dayTime;

    /** Starts counting from now. */
    public void start(Level level) {
        gameTime = level.getGameTime();
        dayTime = level.getDayTime();
    }

    /** The ticks since the last call. The client just counts along, and hears from the server when it is more. */
    public int advance(Level level) {
        if (level.isClientSide) {
            return 1;
        }
        long passed = gameTime == UNSET ? 1 : Math.max(level.getGameTime() - gameTime, 0);
        // Sleeping moves only the sun. More than a day at once is a command
        long slept = gameTime == UNSET ? 0 : Math.clamp(level.getDayTime() - dayTime - passed, 0, DAY);
        start(level);
        return (int) Math.min(passed + slept, Integer.MAX_VALUE / 2);
    }

    public void save(CompoundTag tag) {
        tag.putLong("LastGameTime", gameTime);
        tag.putLong("LastDayTime", dayTime);
    }

    public void load(CompoundTag tag) {
        gameTime = tag.contains("LastGameTime") ? tag.getLong("LastGameTime") : UNSET;
        dayTime = tag.getLong("LastDayTime");
    }
}
