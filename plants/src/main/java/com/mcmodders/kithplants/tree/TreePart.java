package com.mcmodders.kithplants.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** A block of a tree: trunk, limb or leaves. Only the root knows anything about the tree, and every part can find it. */
public interface TreePart {

    /** Where the root is, or null if this part has lost it. */
    @Nullable
    BlockPos getRoot(BlockGetter level, BlockPos pos, BlockState state);

    /** The limb of the branch it belongs to, or null for the trunk. */
    @Nullable
    BlockPos getLimb(BlockPos pos, BlockState state);

    /** What a block is part of. The branch is -1 for the trunk. */
    record Found(TreeBlockEntity tree, int branch) {
    }

    @Nullable
    static Found find(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TreePart part)) {
            return null;
        }
        BlockPos root = part.getRoot(level, pos, state);
        if (root == null || !(level.getBlockEntity(root) instanceof TreeBlockEntity tree)) {
            return null;
        }
        BlockPos limb = part.getLimb(pos, state);
        int branch = limb == null ? -1 : TreeShape.findSlot(tree.getSlots(), toVector(limb, root));
        return limb != null && branch < 0 ? null : new Found(tree, branch);
    }

    static Vec3i toVector(BlockPos pos, BlockPos root) {
        return pos.subtract(root);
    }
}
