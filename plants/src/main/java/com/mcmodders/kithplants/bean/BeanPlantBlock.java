package com.mcmodders.kithplants.bean;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Beans without a fence post: a bush, or a wild vine on a dead sapling. A plant that was bred to climb stays as short as a
 * bush until somebody puts in a post.
 */
public class BeanPlantBlock extends BushBlock implements BeanPart {

    public static final MapCodec<BeanPlantBlock> CODEC = simpleCodec(BeanPlantBlock::new);

    /** Whether it grows on a dead sapling, as in the wild. */
    public static final BooleanProperty ON_SAPLING = BooleanProperty.create("on_sapling");

    private static final VoxelShape[] BUSHES = {Block.box(5, 0, 5, 11, 6, 11), Block.box(4, 0, 4, 12, 10, 12), Block.box(2, 0, 2, 14, 15, 14)};
    private static final VoxelShape VINE = Block.box(3, 0, 3, 13, 16, 13);

    public BeanPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SECTION, 0).setValue(ON_SAPLING, false));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SECTION, ON_SAPLING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BeanBlockEntity plant = state.getValue(ON_SAPLING) ? null : BeanPart.getPlant(level, pos);
        return plant == null ? VINE : BUSHES[plant.getFoliage(0)];
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return BeanPart.isSoil(state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return BeanPart.isSupported(state, level, pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BeanPart.tick(state, level, pos, random);
    }

    // Putting in a post, and picking

    /** Whether this is a fence that can be the post this plant is missing. */
    public static boolean canPutPost(ItemStack stack, Level level, BlockPos pos, BlockState state) {
        return stack.getItem() instanceof BlockItem fence && BeanPart.isPost(fence.getBlock().defaultBlockState())
                && state.getBlock() instanceof BeanPlantBlock && !state.getValue(ON_SAPLING)
                && BeanPart.getPlant(level, pos) instanceof BeanBlockEntity plant && plant.getBredHeight() > 1;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.BONE_MEAL) && isValidBonemealTarget(level, pos, state)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (BeanPart.canPollinate(stack, level, pos, state)) {
            BeanPart.useFeather(stack, level, pos, state, player, hand);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!canPutPost(stack, level, pos, state)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        BlockState fence = ((BlockItem) stack.getItem()).getBlock().defaultBlockState();
        // Whoever stands in the bush would be stuck in the fence
        if (!level.isUnobstructed(fence, pos, CollisionContext.of(player))) {
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            BeanPart.getPlant(level, pos).putPost(fence);
        }
        SoundType sound = fence.getSoundType(level, pos, player);
        level.playSound(player, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, fence));
        stack.consume(1, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return BeanPart.pick(level, pos, state);
    }

    // Breaking

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BeanPart.beforeBreaking(level, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        BeanPart.afterRemoval(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        BeanBlockEntity plant = BeanPart.getPlant(level, pos);
        return plant == null ? super.getCloneItemStack(state, target, level, pos, player) : plant.getSeed();
    }
}
