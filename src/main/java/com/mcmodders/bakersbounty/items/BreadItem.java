package com.mcmodders.bakersbounty.items;

import com.mcmodders.bakersbounty.dough.Rustic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Baked bread, which can be rustic. */
public class BreadItem extends Item {

    public BreadItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Rustic.name(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (Rustic.is(stack)) {
            tooltip.add(Component.translatable("tooltip.bakersbounty.rustic").withStyle(ChatFormatting.GRAY));
        }
    }
}
