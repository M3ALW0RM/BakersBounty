package com.mcmodders.kithplants;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A block with several plants in it, or a plant with several sides. Whatever a player does goes to the one they aim at. */
public interface Spots {

    /** The spot nearest to a point in the world, or -1 if there is none. */
    int getAimed(Vec3 point);

    /** Its outline within the block. */
    AABB getBox(int spot);
}
