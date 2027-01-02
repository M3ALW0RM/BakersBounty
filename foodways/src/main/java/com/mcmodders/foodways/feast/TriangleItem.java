package com.mcmodders.foodways.feast;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;
import java.util.List;

/** Picks two opposite corners of a dining room, and is then hung up inside. Crouching and using it starts over. */
public class TriangleItem extends BlockItem {

    public TriangleItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** The room it holds, unless that is in another dimension. */
    @Nullable
    public static DiningRoom getRoom(Level level, ItemStack stack) {
        DiningRoom room = stack.get(Feasts.ROOM);
        return room == null || room.dimension() != level.dimension() ? null : room;
    }

    /** Why this room can't be, or null. */
    @Nullable
    public static Component getProblem(Level level, DiningRoom room) {
        BoundingBox box = room.getBox();
        if (box.getXSpan() > DiningRoom.MAX_LENGTH || box.getZSpan() > DiningRoom.MAX_LENGTH) {
            return Component.translatable("message.foodways.room.too_large", box.getXSpan(), box.getZSpan(), DiningRoom.MAX_LENGTH);
        }
        if (box.getYSpan() > DiningRoom.MAX_HEIGHT) {
            return Component.translatable("message.foodways.room.too_high", box.getYSpan(), DiningRoom.MAX_HEIGHT);
        }
        return DiningRooms.overlaps(level, room) ? Component.translatable("message.foodways.room.overlaps") : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            return startOver(level, player, stack);
        }
        DiningRoom room = getRoom(level, stack);
        if (room != null && room.isComplete()) {
            return super.useOn(context);
        }
        DiningRoom picked = room == null ? DiningRoom.startingAt(level, context.getClickedPos()) : room.to(context.getClickedPos());
        Component problem = picked.isComplete() ? getProblem(level, picked) : null;
        if (problem != null) {
            tell(level, player, problem);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            stack.set(Feasts.ROOM, picked);
            chime(level, context.getClickedPos(), picked.isComplete() ? 1.6F : 1.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return player.isSecondaryUseActive() && startOver(level, player, stack).consumesAction()
                ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide) : InteractionResultHolder.pass(stack);
    }

    private static InteractionResult startOver(Level level, Player player, ItemStack stack) {
        if (!stack.has(Feasts.ROOM)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            stack.remove(Feasts.ROOM);
            chime(level, player.blockPosition(), 0.8F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        DiningRoom room = getRoom(level, context.getItemInHand());
        Component problem = room == null || !room.isComplete() ? Component.translatable("message.foodways.room.none")
                : !room.contains(context.getClickedPos()) ? Component.translatable("message.foodways.room.outside") : getProblem(level, room);
        if (problem != null) {
            if (context.getPlayer() != null) {
                tell(level, context.getPlayer(), problem);
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    private static void tell(Level level, Player player, Component problem) {
        if (!level.isClientSide) {
            player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
        }
    }

    private static void chime(Level level, BlockPos pos, float pitch) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5F, pitch);
    }

    /** Such as "9 × 7". */
    public static Component describe(DiningRoom room) {
        BoundingBox box = room.getBox();
        return Component.translatable("message.foodways.room.size", box.getXSpan(), box.getZSpan());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        DiningRoom room = stack.get(Feasts.ROOM);
        if (room != null && room.isComplete()) {
            lines.add(describe(room).copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
