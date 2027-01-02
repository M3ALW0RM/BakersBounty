package com.mcmodders.kithplants.bean;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;

/**
 * A fence post with beans climbing it. It stays a fence in every way: it connects, holds animals and takes a lead. Which
 * fence it was is in the {@link BeanBlockEntity}. Hitting it takes off the vine and leaves the post.
 */
public class BeanVineBlock extends FenceBlock implements BeanPart {

    public static final MapCodec<FenceBlock> CODEC = simpleCodec(BeanVineBlock::new);

    /** A plant that is walked on as a fence. */
    public static final SoundType SOUND = new SoundType(1, 1, SoundEvents.CROP_BREAK, SoundEvents.WOOD_STEP,
            SoundEvents.CROP_PLANTED, SoundEvents.CROP_BREAK, SoundEvents.WOOD_FALL);

    private static final VoxelShape VINE = Block.box(3, 0, 3, 13, 16, 13);

    private final Map<BlockState, VoxelShape> shapes;

    public BeanVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SECTION, 0));
        shapes = getShapeForEachState(state -> Shapes.or(shapeByIndex[getAABBIndex(state)], VINE));
    }

    @Override
    public MapCodec<FenceBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SECTION);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    /** The post without the vine. */
    private static BlockState getPost(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof BeanBlockEntity part ? part.getPost(state) : BeanBlockEntity.PLAIN_POST;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !BeanPart.isSupported(state, level, pos) ? getPost(level, pos, state)
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BeanPart.tick(state, level, pos, random);
    }

    // Picking

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.BONE_MEAL) && isValidBonemealTarget(level, pos, state)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (BeanPart.canPollinate(stack, level, pos, state)) {
            BeanPart.useFeather(stack, level, pos, state, player, hand);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return !stack.is(Items.LEAD) && BeanPart.canPick(level, pos, state)
                ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult result = BeanPart.pick(level, pos, state);
        return result == InteractionResult.PASS ? super.useWithoutItem(state, level, pos, player, hit) : result;
    }

    // Breaking

    /** The vine comes right off. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BeanPart.beforeBreaking(level, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        return level.setBlock(pos, getPost(level, pos, state), level.isClientSide ? Block.UPDATE_ALL_IMMEDIATE : Block.UPDATE_ALL);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        BeanPart.afterRemoval(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** What grew on it drops by itself. The post does only if it goes too, such as in an explosion. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        boolean byHand = params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player
                && params.getOptionalParameter(LootContextParams.EXPLOSION_RADIUS) == null;
        return byHand || !(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BeanBlockEntity part)
                ? List.of() : part.getPost(state).getDrops(params);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getPost(level, pos, state).getFlammability(level, pos, side);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getPost(level, pos, state).getFireSpreadSpeed(level, pos, side);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        BeanBlockEntity plant = BeanPart.getPlant(level, pos);
        return plant == null ? new ItemStack(getPost(level, pos, state).getBlock()) : plant.getSeed();
    }
}
