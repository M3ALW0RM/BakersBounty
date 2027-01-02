package com.mcmodders.kithplants.bean;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.common.CommonHooks;

import javax.annotation.Nullable;

/**
 * One block of a bean plant, which is {@link BeanVineBlock} around a fence post and {@link BeanPlantBlock} without one. The
 * lowest one, its foot, has everything about the plant in its {@link BeanBlockEntity}.
 */
public interface BeanPart extends EntityBlock, BonemealableBlock {

    /** Counted from the foot. */
    IntegerProperty SECTION = IntegerProperty.create("section", 0, BeanLooks.TALLEST - 1);

    int LIGHT = 9;

    static BlockPos getFoot(BlockPos pos, BlockState state) {
        return pos.below(state.getValue(SECTION));
    }

    static boolean isPart(BlockState state, int section) {
        return state.getBlock() instanceof BeanPart && state.getValue(SECTION) == section;
    }

    /** The plant that this block is part of, or null if it isn't or the rest of it is missing. */
    @Nullable
    static BeanBlockEntity getPlant(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BeanPart)) {
            return null;
        }
        BlockPos foot = getFoot(pos, state);
        return isPart(level.getBlockState(foot), 0) && level.getBlockEntity(foot) instanceof BeanBlockEntity plant ? plant : null;
    }

    /** What a vine can climb: any wooden fence that nothing grows on yet. */
    static boolean isPost(BlockState state) {
        return state.getBlock() instanceof FenceBlock && !(state.getBlock() instanceof BeanPart)
                && state.is(BlockTags.WOODEN_FENCES) && state.getFluidState().isEmpty();
    }

    static boolean isSoil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.getBlock() instanceof FarmBlock;
    }

    /** Whether what it stands on is still there. */
    static boolean isSupported(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        int section = state.getValue(SECTION);
        return section == 0 ? isSoil(below) : isPart(below, section - 1);
    }

    @Override
    default BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BeanBlockEntity(pos, state);
    }

    // Growing

    static void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BeanBlockEntity plant = getPlant(level, pos);
        if (plant != null && level.isAreaLoaded(pos, 1) && level.getRawBrightness(pos, 0) >= LIGHT && CommonHooks.canCropGrow(level, pos, state, true)) {
            // First, because its own growth can be the last of it
            plant.feed(level, random);
            plant.grow(state.getValue(SECTION), random);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    @Override
    default boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        BeanBlockEntity plant = getPlant(level, pos);
        return plant != null && plant.canBoost(state.getValue(SECTION));
    }

    @Override
    default boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    default void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BeanBlockEntity plant = getPlant(level, pos);
        if (plant != null) {
            plant.boost(state.getValue(SECTION), random);
        }
    }

    // Pollinating by hand, with a feather (Benji's idea, after Gregor Mendel's brush)

    /** Whether a feather can take pollen here, or leave what is on it. */
    static boolean canPollinate(ItemStack stack, BlockGetter level, BlockPos pos, BlockState state) {
        return (stack.is(Items.FEATHER) || stack.getItem() instanceof PollenFeatherItem)
                && getPlant(level, pos) instanceof BeanBlockEntity plant && plant.isFlowering(state.getValue(SECTION));
    }

    /** All the flowers on a plant have the same pollen, and taking it does nothing to them. */
    static void useFeather(ItemStack stack, Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BeanBlockEntity plant = getPlant(level, pos);
        ItemStack after;
        if (stack.getItem() instanceof PollenFeatherItem) {
            plant.pollinate(state.getValue(SECTION), PollenFeatherItem.getPollen(stack), level.random);
            after = new ItemStack(Items.FEATHER);
        } else {
            after = PollenFeatherItem.of(plant.getBean());
        }
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, after));
        level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.6F, 1.4F);
        server.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.25, 0.2, 0.25, 0);
    }

    // Picking

    static boolean canPick(Level level, BlockPos pos, BlockState state) {
        BeanBlockEntity plant = getPlant(level, pos);
        return plant != null && plant.getPods(state.getValue(SECTION)).canPick();
    }

    static InteractionResult pick(Level level, BlockPos pos, BlockState state) {
        if (!canPick(level, pos, state)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
            BeanBlockEntity plant = getPlant(level, pos);
            plant.pick(state.getValue(SECTION)).forEach(stack -> Block.popResource(level, pos, stack));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // Breaking

    /** In creative mode nothing drops. */
    static void beforeBreaking(Level level, BlockPos pos, Player player) {
        BeanBlockEntity plant = getPlant(level, pos);
        if (plant != null && !level.isClientSide && player.isCreative()) {
            plant.dropNothing();
        }
    }

    /** However this block was lost, the vine above it comes down too. */
    static void afterRemoval(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (!level.isClientSide && !isPart(newState, state.getValue(SECTION))
                && level.getBlockEntity(getFoot(pos, state)) instanceof BeanBlockEntity plant) {
            plant.lose(state.getValue(SECTION));
        }
    }
}
