package com.mcmodders.kithplants.chili;

import com.mcmodders.foodways.Foodways;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Seeds of one strain. Renaming them, or the chili, names the variety: see {@link ChiliBlockEntity}. */
public class ChiliSeedItem extends ItemNameBlockItem {

    public ChiliSeedItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks().name();
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.kithplants.named_seeds", name);
    }

    /** What will grow from them. Seeds of different strains look the same. */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(ChiliLooks.describe(stack.getOrDefault(Foodways.STRAIN, ChiliBlock.WILD).looks(), false));
    }
}
