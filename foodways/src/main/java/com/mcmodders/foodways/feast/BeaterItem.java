package com.mcmodders.foodways.feast;

import com.mcmodders.foodways.Foodways;
import com.mcmodders.foodways.client.MarkWheelScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Strikes the triangle, and marks what the blocks of its dining room are. Crouching and using it picks the mark, and
 * holding use sweeps it over many blocks.
 */
public class BeaterItem extends Item {

    public BeaterItem(Properties properties) {
        super(properties);
    }

    public static Mark getMark(ItemStack beater) {
        return beater.getOrDefault(Feasts.MARK, Mark.CHAIR);
    }

    /** The block that a click here is about: the table under food, and the floor under grass or a carpet's edge. */
    public static BlockPos getTarget(Level level, BlockPos clicked) {
        BlockState state = level.getBlockState(clicked);
        return state.is(Foodways.SETTING) || state.is(Feasts.GIFT) || state.canBeReplaced() ? clicked.below() : clicked;
    }

    public static Optional<TriangleBlockEntity> findRoom(Level level, BlockPos target, Mark mark) {
        return mark == Mark.ENTRANCE ? DiningRooms.near(level, target) : DiningRooms.at(level, target);
    }

    /** Why this can't be marked, or null. Both sides ask. */
    @Nullable
    public static Component getProblem(Level level, BlockPos target, Mark mark) {
        TriangleBlockEntity triangle = findRoom(level, target, mark).orElse(null);
        if (triangle == null) {
            return Component.translatable(mark == Mark.ENTRANCE ? "message.foodways.beater.too_far" : "message.foodways.beater.no_room");
        }
        if (triangle.isFeasting()) {
            return Component.translatable("message.foodways.feast.running");
        }
        return mark == Mark.ENTRANCE && !(Seating.isFree(level, target.above()) && Seating.isFree(level, target.above(2)))
                ? Component.translatable("message.foodways.beater.entrance_blocked") : null;
    }

    // Before the block gets the click, or marking a barrel would open it
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            return openWheel(level, context.getHand());
        }
        if (level.getBlockState(context.getClickedPos()).is(Feasts.TRIANGLE) || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        Mark mark = getMark(stack);
        BlockPos target = getTarget(level, context.getClickedPos());
        Component problem = getProblem(level, target, mark);
        if (problem != null) {
            if (!level.isClientSide) {
                player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.CONSUME;
        }
        TriangleBlockEntity triangle = findRoom(level, target, mark).orElseThrow();
        if (triangle.getRoom().orElseThrow().getMark(target) == mark) {
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            triangle.setMark(target, mark);
            level.playSound(null, target, SoundEvents.COPPER_HIT, SoundSource.PLAYERS, 0.7F, mark == Mark.NONE ? 0.8F : 1.4F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return new InteractionResultHolder<>(player.isSecondaryUseActive() ? openWheel(level, hand) : InteractionResult.PASS, player.getItemInHand(hand));
    }

    private static InteractionResult openWheel(Level level, InteractionHand hand) {
        if (level.isClientSide) {
            MarkWheelScreen.open(hand);
        }
        return InteractionResult.CONSUME;
    }
}
