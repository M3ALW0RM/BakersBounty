package com.mcmodders.kithplants.tree;

import com.mcmodders.kithplants.KithPlants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** One full-grown wild tree. Some have stronger trunks than others, but the strongest have to be bred. */
public class WildTreeFeature extends Feature<WildTreeFeature.Config> {

    public record Config(TreeKind kind) implements FeatureConfiguration {

        public static final Codec<Config> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TreeKind.CODEC.fieldOf("kind").forGetter(Config::kind)
        ).apply(instance, Config::new));
    }

    /** By strength, how likely it is or anything weaker. */
    private static final float[] STRENGTHS = {0.4F, 0.8F, 1};

    public WildTreeFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        BlockPos root = context.origin();
        RandomSource random = context.random();
        TreeKind kind = context.config().kind();
        float roll = random.nextFloat();
        int strength = 0;
        while (roll >= STRENGTHS[strength]) {
            strength++;
        }
        if (!level.getBlockState(root.below()).is(BlockTags.DIRT)) {
            return false;
        }
        for (int at = 0; at <= TreeShape.getFullHeight(strength) + TreeShape.CROWN; at++) {
            BlockState state = level.getBlockState(root.above(at));
            if (!state.isAir() && !(state.canBeReplaced() && state.getFluidState().isEmpty())) {
                return false;
            }
        }
        level.setBlock(root, KithPlants.TREE_TRUNK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(root) instanceof TreeBlockEntity tree) {
            tree.growWild(kind, TreeLooks.wild(kind, strength, random), random);
            tree.build(level);
            return true;
        }
        return false;
    }
}
