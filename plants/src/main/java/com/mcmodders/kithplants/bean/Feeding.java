package com.mcmodders.kithplants.bean;

import com.mcmodders.foodways.breeding.Strain;
import com.mcmodders.kithplants.Feedable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What only beans do: a green plant feeds the blocks around its foot. A plant there that doesn't suit the climate yet takes
 * one step (see {@link Feedable}), and any other grows faster. Nothing is ever slowed down by it.
 */
public final class Feeding {

    private Feeding() {
    }

    /** Whether there are green beans that reach this plant. */
    public static boolean isFed(Level level, BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos foot = pos.offset(x, 0, z);
                if ((x != 0 || z != 0) && level.hasChunkAt(foot) && BeanPart.isPart(level.getBlockState(foot), 0)
                        && level.getBlockEntity(foot) instanceof BeanBlockEntity plant && plant.isFeeding() && BeanLooks.feeds(plant.getStrain(), x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * For each random tick of a block of the vine, so taller ones do more. Always one of the eight blocks around it, whether the
     * roots reach there or not, so that each block they do reach gets the same.
     */
    static void feed(ServerLevel level, BlockPos foot, Strain strain, RandomSource random) {
        int spot = random.nextInt(8);
        int at = spot < 4 ? spot : spot + 1;
        int x = at % 3 - 1;
        int z = at / 3 - 1;
        BlockPos pos = foot.offset(x, 0, z);
        BlockState state = level.getBlockState(pos);
        if (!BeanLooks.feeds(strain, x, z) || state.getBlock() instanceof BeanPart) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof Feedable plant && !plant.canGrowFaster()) {
            if (plant.isFed()) {
                sparkle(level, pos);
            }
        } else if ((state.is(BlockTags.CROPS) || state.getBlock() instanceof BushBlock || level.getBlockEntity(pos) instanceof Feedable)
                && state.isRandomlyTicking()) {
            state.randomTick(level, pos, random);
            sparkle(level, pos);
        }
    }

    private static void sparkle(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 4, 0.3, 0.25, 0.3, 0);
    }
}
