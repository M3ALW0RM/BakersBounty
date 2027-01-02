package com.mcmodders.kithplants.tree;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** The wood of a branch, next to the trunk or on top of it, with leaves all around. Cut off, it is a stub to graft onto. */
public class LimbBlock extends BranchBlock {

    public static final MapCodec<LimbBlock> CODEC = simpleCodec(LimbBlock::new);

    /** Away from the trunk. */
    public static final DirectionProperty FACING = DirectionProperty.create("facing", direction -> direction != Direction.DOWN);
    public static final BooleanProperty STUB = BooleanProperty.create("stub");

    private static final Map<Direction, VoxelShape> STUBS = new EnumMap<>(Map.of(
            Direction.UP, box(4, 0, 4, 12, 5, 12),
            Direction.NORTH, box(4, 4, 11, 12, 12, 16),
            Direction.SOUTH, box(4, 4, 0, 12, 12, 5),
            Direction.WEST, box(11, 4, 4, 16, 12, 12),
            Direction.EAST, box(0, 4, 4, 5, 12, 12)));

    public LimbBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(STUB, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STUB);
    }

    @Override
    public BlockPos getLimb(BlockPos pos, BlockState state) {
        return pos;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STUB) ? STUBS.get(state.getValue(FACING)) : Shapes.block();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Found found = TreePart.find(level, pos);
        if (found != null && player.isCreative()) {
            found.tree().dropNothing();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this)) {
            BlockPos root = getRoot(level, pos, state);
            if (root != null && level.getBlockEntity(root) instanceof TreeBlockEntity tree && !tree.isBuilding()) {
                int slot = TreeShape.findSlot(tree.getSlots(), TreePart.toVector(pos, root));
                if (slot >= 0) {
                    tree.loseLimb(slot);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
