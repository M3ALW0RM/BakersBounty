package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.blockentities.DoughBlockEntity;
import com.mcmodders.bakersbounty.dough.Flour;
import com.mcmodders.bakersbounty.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Flour. Used on top of a solid block, it is heaped there to make dough by hand (see DoughBlockEntity). */
public class FlourItem extends Item {

    private final Flour flour;

    public FlourItem(Flour flour, Properties properties) {
        super(properties);
        this.flour = flour;
    }

    public Flour getFlour() {
        return flour;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos pos = ModBlocks.DOUGH.get().findPlace(context);
        if (pos == null) {
            return InteractionResult.PASS;
        }

        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!DoughBlockEntity.hasEnoughFlour(player, context.getItemInHand())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            level.setBlock(pos, ModBlocks.DOUGH.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof DoughBlockEntity blockEntity) {
                blockEntity.addFlour(player, context.getItemInHand(), flour);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.bakersbounty.flour").withStyle(ChatFormatting.GRAY));
    }
}
