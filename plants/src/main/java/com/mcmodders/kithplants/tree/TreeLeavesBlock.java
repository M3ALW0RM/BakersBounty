package com.mcmodders.kithplants.tree;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Leaves of one branch, and the fruit under them. Broken ones grow back slowly, and they go with their limb. */
public class TreeLeavesBlock extends BranchBlock {

    public static final MapCodec<TreeLeavesBlock> CODEC = simpleCodec(TreeLeavesBlock::new);

    /** Which of the {@link TreeShape.Cell}s around the limb this is. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, TreeShape.MOST_CELLS - 1);

    public TreeLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LimbBlock.FACING, Direction.UP).setValue(PART, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LimbBlock.FACING, PART);
    }

    @Override
    public BlockPos getLimb(BlockPos pos, BlockState state) {
        return TreeShape.getLimb(pos, state.getValue(LimbBlock.FACING), state.getValue(PART));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this)) {
            BlockPos root = getRoot(level, pos, state);
            if (root != null && level.getBlockEntity(root) instanceof TreeBlockEntity tree && !tree.isBuilding()) {
                tree.loseLeaves(pos);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // As Minecraft's leaves

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
