package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.blockentities.StarterBlockEntity;
import com.mcmodders.bakersbounty.dough.Starter;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import com.mcmodders.bakersbounty.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A bowl of starter, which makes dough rise. It has to stand on a block to grow (see StarterBlockEntity). */
public class StarterItem extends Item {

    private static final int BAR_COLOR = 0xE8D9A8;
    private static final int BAR_WIDTH = 13;

    public StarterItem(Properties properties) {
        super(properties.stacksTo(1).component(ModDataComponents.STARTER, Starter.READY));
    }

    public static Starter get(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.STARTER, Starter.READY);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return setDown(context);
    }

    /** Puts the held bowl on top of the block. */
    static InteractionResult setDown(UseOnContext context) {
        BlockPos pos = ModBlocks.STARTER.get().findPlace(context);
        if (pos == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlock(pos, ModBlocks.STARTER.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof StarterBlockEntity bowl) {
                bowl.setDown(context.getItemInHand());
            }
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return get(stack).getFullness() < 1;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(get(stack).getFullness() * BAR_WIDTH);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(get(stack).describe().copy().withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.bakersbounty.starter").withStyle(ChatFormatting.GRAY));
    }
}
