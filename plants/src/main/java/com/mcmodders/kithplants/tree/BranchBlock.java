package com.mcmodders.kithplants.tree;

import com.mcmodders.kithplants.KithPlants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.Tags;

import javax.annotation.Nullable;

/** What a limb and its leaves have in common: whatever a player does to any block of a branch is done to the branch. */
public abstract class BranchBlock extends Block implements BonemealableBlock, TreePart {

    private static final float BONE_MEAL_CHANCE = 0.45F;

    protected BranchBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockPos getRoot(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos limb = getLimb(pos, state);
        BlockState wood = level.getBlockState(limb);
        if (!wood.is(KithPlants.TREE_LIMB)) {
            // While the limb is being taken away, its own state is still at hand
            if (!limb.equals(pos)) {
                return null;
            }
            wood = state;
        }
        Direction facing = wood.getValue(LimbBlock.FACING);
        BlockPos trunk = facing == Direction.UP ? limb.below() : limb.relative(facing.getOpposite());
        BlockState bark = level.getBlockState(trunk);
        return bark.getBlock() instanceof TrunkBlock block ? block.getRoot(level, trunk, bark) : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Found found = TreePart.find(level, pos);
        if (found == null) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        TreeBlockEntity tree = found.tree();
        int slot = found.branch();
        if (stack.is(Tags.Items.TOOLS_SHEAR) && tree.canCut(slot)) {
            if (!level.isClientSide) {
                BlockPos at = hit.getBlockPos().relative(hit.getDirection());
                tree.cut(slot).forEach(drop -> popResource(level, at, drop));
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1, 0.8F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof TreeItem.Cutting cutting && tree.canGraft(slot)) {
            if (!level.isClientSide) {
                tree.graft(slot, cutting.getKind(), TreeLooks.of(stack, cutting.getKind()));
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.AZALEA_PLACE, SoundSource.BLOCKS, 1, 0.8F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        // Bone meal would otherwise pick it
        return stack.is(Items.BONE_MEAL) && tree.canBoost(slot) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Found found = TreePart.find(level, pos);
        if (found == null || !found.tree().getBranch(found.branch()).isRipe()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            popResource(level, hit.getBlockPos().relative(hit.getDirection()), found.tree().pick(found.branch()));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8F + level.random.nextFloat() * 0.4F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return TrunkBlock.canBoost(level, pos);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < BONE_MEAL_CHANCE;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        TrunkBlock.boost(level, random, pos);
    }

    /** What a pair of shears would get, or the kind it is if it can't be cut. */
    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        Found found = TreePart.find(level, pos);
        if (found == null) {
            return ItemStack.EMPTY;
        }
        Branch branch = found.tree().getBranch(found.branch());
        return found.tree().canCut(found.branch()) ? TreeItem.of(branch.kind().getBranch(), branch.strain(), 1)
                : new ItemStack(branch.kind().getBranch());
    }
}
