package com.mcmodders.foodways.feast;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * The triangle of a dining room, on a wall or under a ceiling. Using it opens the planner, paper turns into blank
 * invitations at it, and the beater calls the guests. Drawn by TriangleRenderer, because it swings.
 */
public class TriangleBlock extends BaseEntityBlock {

    public static final MapCodec<TriangleBlock> CODEC = simpleCodec(TriangleBlock::new);
    /** Away from the wall. Under a ceiling, the side that shows the triangle. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** From the ceiling. */
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;

    private static final VoxelShape HANGING_SHAPE = Block.box(3, 2, 3, 13, 16, 13);
    private static final Map<Direction, VoxelShape> WALL_SHAPES = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(2, 1, 8, 14, 15, 16),
            Direction.SOUTH, Block.box(2, 1, 0, 14, 15, 8),
            Direction.WEST, Block.box(8, 1, 2, 16, 15, 14),
            Direction.EAST, Block.box(0, 1, 2, 8, 15, 14)));

    public TriangleBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HANGING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HANGING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TriangleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Feasts.TRIANGLE_ENTITY.get(), TriangleBlockEntity::tick);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HANGING) ? HANGING_SHAPE : WALL_SHAPES.get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction direction : context.getNearestLookingDirections()) {
            BlockState state = direction.getAxis().isHorizontal()
                    ? defaultBlockState().setValue(FACING, direction.getOpposite())
                    : defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(HANGING, true);
            if (direction != Direction.DOWN && state.canSurvive(context.getLevel(), context.getClickedPos())) {
                return state;
            }
        }
        return null;
    }

    private static Direction getSupport(BlockState state) {
        return state.getValue(HANGING) ? Direction.UP : state.getValue(FACING).getOpposite();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.relative(getSupport(state)), getSupport(state).getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == getSupport(state) && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.PAPER)) {
            if (!level.isClientSide) {
                stack.consume(1, player);
                player.getInventory().placeItemBackInInventory(Feasts.BLANK_INVITATION.toStack());
                level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 1.2F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Feasts.BEATER) && level.getBlockEntity(pos) instanceof TriangleBlockEntity triangle) {
            if (!level.isClientSide) {
                Component problem = triangle.call(player);
                level.blockEvent(pos, this, 0, 0);
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 3, 1.9F);
                // What is missing shows at the crosshair already
                if (problem == null) {
                    player.displayClientMessage(Component.translatable("message.foodways.feast.called"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TriangleBlockEntity triangle) {
            triangle.seatHost(player);
            player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new PlannerMenu(id, inventory, pos),
                    Component.translatable("screen.foodways.planner")), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        return level.getBlockEntity(pos) instanceof TriangleBlockEntity triangle && triangle.triggerEvent(id, param);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TriangleBlockEntity triangle) {
            triangle.dropInvitations();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
