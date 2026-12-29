package com.mcmodders.foodways.meal;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Food set out around a candle or campfire, up to four to a block. It has no item: using food near one places it (see Meals). */
public class SettingBlock extends BaseEntityBlock {

    public static final MapCodec<SettingBlock> CODEC = simpleCodec(SettingBlock::new);
    private static final VoxelShape DEFAULT_SHAPE = Block.box(1, 0, 1, 15, 2, 15);

    public SettingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SettingBlockEntity(pos, state);
    }

    // Drawn by SettingRenderer
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    // Only the food itself, so that the free spots between can still be clicked
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof SettingBlockEntity setting && !setting.isEmpty()
                ? setting.getOutline() : DEFAULT_SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    /** Takes a bite during a meal. Otherwise an empty hand picks the food up again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SettingBlockEntity setting)) {
            return InteractionResult.PASS;
        }
        int spot = setting.getFoodNear(hit.getLocation());
        if (spot < 0) {
            return InteractionResult.PASS;
        }
        if (setting.canBite(spot)) {
            boolean fed = setting.canFeed(player, spot);
            boolean bitten = !level.isClientSide && setting.bite(player, spot);
            // Only the server knows what a full player has tasted, so it swings the arm for a taste. A refused bite is
            // still handled, so that the click doesn't use what is in the hand
            return (level.isClientSide ? fed : bitten && !fed) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        if (player.getMainHandItem().isEmpty() && player.mayBuild()) {
            if (!level.isClientSide) {
                setting.pickUp(player, spot);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SettingBlockEntity setting) {
            setting.dropFood();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Hot food steams, which is how a hot supper can be told from a cold meal. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SettingBlockEntity setting) {
            for (int spot = 0; spot < SettingBlockEntity.SPOTS; spot++) {
                if (MealReading.isHot(setting.getFood(spot)) && random.nextInt(3) == 0) {
                    Vec3 center = setting.getCenter(spot);
                    level.addParticle(ParticleTypes.WHITE_SMOKE, center.x + random.triangle(0, 0.08), center.y + 0.1,
                            center.z + random.triangle(0, 0.08), 0, 0.01, 0);
                }
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof SettingBlockEntity setting) {
            int spot = setting.getFoodNear(target.getLocation());
            return spot < 0 ? ItemStack.EMPTY : setting.getFood(spot).copy();
        }
        return ItemStack.EMPTY;
    }
}
